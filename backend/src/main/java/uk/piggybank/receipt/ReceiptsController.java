package uk.piggybank.receipt;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import uk.piggybank.account.Me;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/receipts")
public class ReceiptsController {

    private final ReceiptService receipts;
    private final Clock clock;

    public ReceiptsController(ReceiptService receipts, Clock clock) {
        this.receipts = receipts;
        this.clock = clock;
    }

    /** The phone sends the photo as a multipart form with one part called "image". */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ReceiptService.ReceiptView upload(@AuthenticationPrincipal Jwt token,
                                             @RequestPart("image") MultipartFile image) throws IOException {
        return receipts.upload(Me.id(token), image.getBytes(), image.getContentType());
    }

    /** Receipts between two dates, newest first. Without dates: the last 30 days. */
    @GetMapping
    public List<ReceiptService.ReceiptView> list(
            @AuthenticationPrincipal Jwt token,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(30);
        return receipts.list(Me.id(token), start, end);
    }

    @GetMapping("/{id}")
    public ReceiptService.ReceiptView get(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return receipts.get(Me.id(token), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        receipts.delete(Me.id(token), id);
    }
}
