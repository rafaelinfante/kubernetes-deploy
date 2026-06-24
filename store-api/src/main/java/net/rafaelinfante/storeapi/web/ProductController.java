package net.rafaelinfante.storeapi.web;

import java.util.List;
import net.rafaelinfante.storeapi.catalog.Product;
import net.rafaelinfante.storeapi.catalog.ProductCatalog;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/products")
class ProductController {

    private final ProductCatalog catalog;

    ProductController(ProductCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    List<Product> list() {
        return catalog.findAll();
    }

    @GetMapping("/{sku}")
    Product bySku(@PathVariable String sku) {
        return catalog.findBySku(sku)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No product with sku " + sku));
    }
}
