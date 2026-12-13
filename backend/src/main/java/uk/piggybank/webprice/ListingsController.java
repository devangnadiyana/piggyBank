package uk.piggybank.webprice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.price.ProductService;
import uk.piggybank.price.Store;

import java.net.URI;
import java.util.Locale;
import java.util.UUID;

/**
 * Says where a shop shows a product's price: PUT /api/products/{id}/listings/TESCO with a URL.
 *
 * Only addresses on hosts in piggybank.web-prices.allowed-hosts are accepted. That list is set by
 * whoever runs the server, so no user can make the server visit an address of their choosing.
 */
@RestController
public class ListingsController {

    public record ListingRequest(@NotBlank @Size(max = 2000) String url) {
    }

    public record ListingView(UUID id, UUID productId, Store store, String url) {
    }

    private final StoreListingRepository listings;
    private final ProductService products;
    private final WebPriceSettings settings;

    public ListingsController(StoreListingRepository listings, ProductService products, WebPriceSettings settings) {
        this.listings = listings;
        this.products = products;
        this.settings = settings;
    }

    @PutMapping("/api/products/{productId}/listings/{store}")
    @Transactional
    public ListingView put(@PathVariable UUID productId, @PathVariable Store store, @Valid @RequestBody ListingRequest request) {
        products.require(productId);
        URI address;
        try {
            address = URI.create(request.url().strip());
        } catch (IllegalArgumentException notAnAddress) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "url: not a web address");
        }
        String host = address.getHost() == null ? "" : address.getHost().toLowerCase(Locale.ROOT);
        boolean allowed = settings.allowedHosts().stream().anyMatch(allowedHost -> allowedHost.equalsIgnoreCase(host));
        if (!"https".equals(address.getScheme()) || !allowed) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "url: must be an https address on an allowed shop website");
        }
        StoreListing listing = listings.findByProductIdAndStore(productId, store)
                .orElseGet(() -> listings.save(new StoreListing(productId, store, address.toString())));
        listing.setUrl(address.toString());
        return new ListingView(listing.getId(), listing.getProductId(), listing.getStore(), listing.getUrl());
    }
}
