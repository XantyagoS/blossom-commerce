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
                product("Red Rose Bouquet", "A dozen long-stem red roses wrapped with seasonal greenery",
                        6_490L, 25, "bouquets"),
                product("White Phalaenopsis Orchid", "Double-stem white orchid in a ceramic pot",
                        7_990L, 10, "plants"),
                product("Sunflower Bouquet", "Six bright sunflowers with eucalyptus",
                        4_490L, 30, "bouquets"),
                product("Mini Succulent Trio", "Three small succulents in terracotta pots",
                        2_990L, 50, "plants"),
                product("Tulip Gift Box", "Nine assorted tulips in a keepsake box",
                        5_990L, 15, "arrangements"),
                product("Pink Peony Bouquet", "Hand-tied seasonal pink peonies",
                        8_990L, 8, "bouquets"),
                product("English Lavender Pot", "Fragrant English lavender in a 6-inch pot",
                        2_490L, 40, "plants"),
                product("Wildflower Basket", "Rustic basket of mixed seasonal wildflowers",
                        6_990L, 12, "arrangements"));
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
