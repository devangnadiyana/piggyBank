package uk.piggybank.price;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
public class ProductService {

    private final ProductRepository products;
    private final Clock clock;

    public ProductService(ProductRepository products, Clock clock) {
        this.products = products;
        this.clock = clock;
    }

    /** The product with this name, made first if it does not exist yet. */
    @Transactional
    public Product findOrCreate(String name) {
        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A product needs a name.");
        }
        Product candidate = new Product(name, clock.instant());
        if (candidate.getNormalisedName().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That product name has no letters or numbers in it.");
        }
        products.insertIfAbsent(candidate.getId(), candidate.getName(), candidate.getNormalisedName(), clock.instant());
        // Whether this call inserted the row or someone else had already, it is there now.
        return products.findByNormalisedName(candidate.getNormalisedName()).orElseThrow();
    }

    @Transactional(readOnly = true)
    public Product require(UUID productId) {
        return products.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such product."));
    }

    @Transactional(readOnly = true)
    public List<Product> search(String query) {
        String fragment = Product.normalise(query == null ? "" : query);
        if (fragment.isEmpty()) {
            return List.of();
        }
        return products.findTop20ByNormalisedNameContainingOrderByNormalisedName(fragment);
    }
}
