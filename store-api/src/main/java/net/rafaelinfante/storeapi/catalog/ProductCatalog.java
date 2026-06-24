package net.rafaelinfante.storeapi.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * A tiny in-memory read model. This service is a deployment target, not a domain app — the catalog
 * exists only to give the chart something real to route to and to make the {@code /api/info} and
 * load demos concrete. It mirrors the product-catalog domain from my legacy-to-modern-refactor repo.
 */
@Component
public class ProductCatalog {

    private final List<Product> products = List.of(
            new Product("DSK-114", "Standing Desk", "furniture", new BigDecimal("389.00")),
            new Product("CHR-204", "Ergonomic Chair", "furniture", new BigDecimal("259.50")),
            new Product("MON-321", "27\" 4K Monitor", "electronics", new BigDecimal("412.99")),
            new Product("KBD-007", "Mechanical Keyboard", "electronics", new BigDecimal("119.90")),
            new Product("LMP-058", "LED Desk Lamp", "lighting", new BigDecimal("44.00")));

    public List<Product> findAll() {
        return products;
    }

    public Optional<Product> findBySku(String sku) {
        return products.stream().filter(p -> p.sku().equalsIgnoreCase(sku)).findFirst();
    }
}
