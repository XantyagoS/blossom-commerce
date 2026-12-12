package com.blossom.commerce.config;

import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.ProductRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Loads a sample catalog when the database is empty (disable with app.seed.enabled=false).
 * Runs once all beans are created, before the web server starts accepting requests.
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final ProductRepository productRepository;

    public DataSeeder(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (productRepository.count() > 0) {
            return;
        }
        List<Product> products = List.of(
                product("Ramo de rosas rojas", "Doce rosas rojas frescas con follaje", 8990000L, 25, "bouquets"),
                product("Orquídea phalaenopsis", "Orquídea blanca en matera de cerámica", 12990000L, 10, "plants"),
                product("Girasoles de temporada", "Bouquet de seis girasoles", 6490000L, 30, "bouquets"),
                product("Suculenta mini", "Suculenta en matera de barro", 1990000L, 50, "plants"),
                product("Caja de tulipanes", "Caja con nueve tulipanes surtidos", 10990000L, 15, "arreglos"));
        productRepository.saveAll(products);
        log.info("Sample catalog loaded: {} products", products.size());
    }

    private static Product product(String name, String description, long price, int stock, String category) {
        Product product = new Product();
        product.setName(name);
        product.setDescription(description);
        product.setPrice(price);
        product.setStock(stock);
        product.setCategory(category);
        return product;
    }
}
