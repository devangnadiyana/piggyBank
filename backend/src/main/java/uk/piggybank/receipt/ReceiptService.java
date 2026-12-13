package uk.piggybank.receipt;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.config.TimeConfig;
import uk.piggybank.money.Amounts;
import uk.piggybank.money.Money;
import uk.piggybank.price.PriceService;
import uk.piggybank.price.PriceSource;
import uk.piggybank.price.ProductService;
import uk.piggybank.price.Store;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Turns a receipt photo into saved spending and shared price history.
 *
 * One upload does three things:
 *   1. the photo is read into lines. This can take several seconds, so it happens before any
 *      database transaction starts: a slow AI call never holds a database connection;
 *   2. the receipt and its lines are saved, which is the person's food spending;
 *   3. every line that is a real product at a known shop becomes a price in the shared history,
 *      which can trigger alerts for anyone watching that product.
 * Steps 2 and 3 run in one transaction: all of it is saved, or none of it.
 */
@Service
public class ReceiptService {

    static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/gif");
    static final int MAX_BYTES = 8 * 1024 * 1024;
    static final int DESCRIPTION_LIMIT = 200;

    public record LineView(int lineNumber, String description, UUID productId, int quantity,
                           String unitPrice, String lineTotal) {
    }

    public record ReceiptView(UUID id, String store, String storeName, LocalDate purchasedOn, String total,
                              boolean linesMatchTotal, Instant createdAt, List<LineView> lines) {
    }

    private final ReceiptReader reader;
    private final ReceiptRepository receipts;
    private final ProductService products;
    private final PriceService prices;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public ReceiptService(ReceiptReader reader, ReceiptRepository receipts, ProductService products,
                          PriceService prices, TransactionTemplate transactions, Clock clock) {
        this.reader = reader;
        this.receipts = receipts;
        this.products = products;
        this.prices = prices;
        this.transactions = transactions;
        this.clock = clock;
    }

    public ReceiptView upload(UUID accountId, byte[] image, String mediaType) {
        if (image == null || image.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The photo is empty.");
        }
        if (image.length > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "The photo is larger than 8 MB.");
        }
        if (mediaType == null || !IMAGE_TYPES.contains(mediaType)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Send a JPEG, PNG, WebP or GIF photo.");
        }

        ReadReceipt read = reader.read(image, mediaType);
        if (read.lines().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "That photo does not look like a receipt. Try a sharp photo of the whole receipt.");
        }
        // TransactionTemplate runs the code inside it in one transaction, written out by hand
        // instead of with @Transactional, so the slow read above stays outside it.
        return transactions.execute(status -> save(accountId, read));
    }

    private ReceiptView save(UUID accountId, ReadReceipt read) {
        LocalDate today = LocalDate.now(clock);
        // A date in the future can only be a misreading, so it is replaced with today.
        LocalDate purchasedOn = read.purchasedOn() == null || read.purchasedOn().isAfter(today) ? today : read.purchasedOn();
        Store store = Store.fromName(read.storeName());
        String storeName = read.storeName().isBlank() ? store.displayName() : shorten(read.storeName(), 120);
        boolean linesMatchTotal = Money.sum(read.lines().stream().map(ReadReceipt.Line::lineTotal).toList()).equals(read.total());

        Receipt receipt = new Receipt(accountId, store, storeName, purchasedOn, read.total(), linesMatchTotal, clock.instant());

        // Today's receipt is news, so its prices are stamped "now" and can alert watchers. An old
        // receipt is history: stamped midday on its date, it improves "usual price" but alerts nobody.
        Instant observedAt = purchasedOn.equals(today)
                ? clock.instant()
                : purchasedOn.atTime(12, 0).atZone(TimeConfig.UK).toInstant();

        int lineNumber = 1;
        for (ReadReceipt.Line line : read.lines()) {
            UUID productId = null;
            boolean isProduct = line.productName() != null && !line.productName().isBlank() && line.unitPrice().isPositive();
            if (isProduct) {
                productId = products.findOrCreate(shorten(line.productName(), 200)).getId();
                // Prices from an unknown shop would be compared with each other as if they were one
                // shop, which would mislead the deal detector, so they are not added to the history.
                if (store != Store.OTHER) {
                    prices.record(productId, store, line.unitPrice(), null, PriceSource.RECEIPT, observedAt, accountId);
                }
            }
            String description = line.description().isBlank() ? "(unreadable line)" : shorten(line.description(), DESCRIPTION_LIMIT);
            receipt.addLine(new ReceiptLine(lineNumber++, description, productId, Math.max(1, line.quantity()),
                    line.unitPrice(), line.lineTotal()));
        }
        return view(receipts.save(receipt));
    }

    @Transactional(readOnly = true)
    public List<ReceiptView> list(UUID accountId, LocalDate from, LocalDate to) {
        return receipts.findByAccountIdAndPurchasedOnBetweenOrderByPurchasedOnDesc(accountId, from, to).stream()
                .map(this::view)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReceiptView get(UUID accountId, UUID receiptId) {
        return view(require(accountId, receiptId));
    }

    @Transactional
    public void delete(UUID accountId, UUID receiptId) {
        receipts.delete(require(accountId, receiptId));
    }

    private Receipt require(UUID accountId, UUID receiptId) {
        // "Not found" rather than "forbidden" for someone else's receipt: it does not even admit it exists.
        return receipts.findByIdAndAccountId(receiptId, accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such receipt."));
    }

    /** Built inside a transaction, because reading receipt.getLines() needs the database. */
    private ReceiptView view(Receipt receipt) {
        List<LineView> lines = receipt.getLines().stream()
                .map(line -> new LineView(line.getLineNumber(), line.getDescription(), line.getProductId(),
                        line.getQuantity(), line.getUnitPrice().toPlainString(), line.getLineTotal().toPlainString()))
                .toList();
        return new ReceiptView(receipt.getId(), receipt.getStore().displayName(), receipt.getStoreName(),
                receipt.getPurchasedOn(), Amounts.plain(receipt.getTotal()), receipt.isLinesMatchTotal(),
                receipt.getCreatedAt(), lines);
    }

    private static String shorten(String text, int limit) {
        String trimmed = text.strip();
        return trimmed.length() <= limit ? trimmed : trimmed.substring(0, limit);
    }
}
