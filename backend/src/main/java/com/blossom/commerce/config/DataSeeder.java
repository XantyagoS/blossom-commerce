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
                product("Abyss Diver 300M", "Automatic dive watch, 42 mm steel case, ceramic bezel, 300 m water resistance",
                        129_900L, 12, "diving"),
                product("Meridian Chronograph", "Quartz chronograph with tachymeter scale and sapphire crystal, 41 mm",
                        54_900L, 20, "chronograph"),
                product("Aviator Pilot Automatic", "Pilot watch with oversized crown and luminous Arabic numerals, 44 mm",
                        89_500L, 8, "aviation"),
                product("Classic Dress 38", "Ultra-thin dress watch with leather strap and rose gold-tone case",
                        64_900L, 15, "dress"),
                product("Trail Field Watch", "Rugged field watch with canvas strap and 100 m water resistance, 40 mm",
                        19_900L, 40, "field"),
                product("Heritage GMT", "Automatic GMT with 24-hour bezel to track a second time zone, 40 mm",
                        149_000L, 5, "travel"),
                product("Pulse Smartwatch", "Smartwatch with heart-rate monitor, GPS and 7-day battery life",
                        24_900L, 30, "smart"),
                product("Skeleton Tourbillon", "Hand-wound skeleton watch with visible tourbillon movement",
                        499_000L, 2, "luxury"));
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
