package uk.piggybank.price;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uk.piggybank.account.Me;
import uk.piggybank.money.Amounts;
import uk.piggybank.money.Money;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Products and their prices.
 *
 * POST /api/prices is how a person reports a price they saw on a shelf. Every report adds to the
 * shared price history, so the more people use the app, the better its "usual price" gets.
 */
@RestController
public class PricesController {

    public record PriceReport(
            @NotBlank @Size(max = 200) String productName,
            @NotBlank String store,
            @NotBlank String price,
            String wasPrice) {
    }

    public record PriceView(String store, String price, String wasPrice, PriceSource source, Instant observedAt) {
        static PriceView of(PriceObservation observation) {
            return new PriceView(observation.getStore().displayName(), observation.getPrice().toPlainString(),
                    Amounts.plain(observation.getWasPrice()), observation.getSource(), observation.getObservedAt());
        }
    }

    public record VerdictView(DealVerdict.Kind kind, String usualPrice, String percentBelowUsual,
                              boolean wasPriceInflated, String summary) {
        static VerdictView of(DealVerdict verdict) {
            return new VerdictView(verdict.kind(), Amounts.plain(verdict.usualPrice()),
                    verdict.percentBelowUsual() == null ? null : verdict.percentBelowUsual().toPlainString(),
                    verdict.wasPriceInflated(), verdict.describe());
        }
    }

    public record ReportResult(UUID productId, String productName, PriceView price, VerdictView verdict) {
    }

    public record ProductView(UUID id, String name, PriceView latestPrice) {
    }

    public record ProductHistory(UUID id, String name, List<PriceView> prices) {
    }

    private final ProductService products;
    private final PriceService prices;
    private final Clock clock;

    public PricesController(ProductService products, PriceService prices, Clock clock) {
        this.products = products;
        this.prices = prices;
        this.clock = clock;
    }

    @PostMapping("/api/prices")
    @ResponseStatus(HttpStatus.CREATED)
    public ReportResult report(@AuthenticationPrincipal Jwt token, @Valid @RequestBody PriceReport report) {
        Money price = Amounts.notNegative("price", report.price());
        Money wasPrice = report.wasPrice() == null || report.wasPrice().isBlank()
                ? null : Amounts.notNegative("wasPrice", report.wasPrice());
        Product product = products.findOrCreate(report.productName());

        PriceService.Recorded recorded = prices.record(product.getId(), Store.fromName(report.store()), price, wasPrice,
                PriceSource.MANUAL, clock.instant(), Me.id(token));
        return new ReportResult(product.getId(), product.getName(),
                PriceView.of(recorded.observation()), VerdictView.of(recorded.verdict()));
    }

    @GetMapping("/api/products")
    public List<ProductView> search(@RequestParam(defaultValue = "") String query) {
        return products.search(query).stream()
                .map(product -> new ProductView(product.getId(), product.getName(),
                        prices.latest(product.getId()).map(PriceView::of).orElse(null)))
                .toList();
    }

    @GetMapping("/api/products/{id}/prices")
    public ProductHistory history(@PathVariable UUID id) {
        Product product = products.require(id);
        return new ProductHistory(product.getId(), product.getName(),
                prices.history(id).stream().map(PriceView::of).toList());
    }
}
