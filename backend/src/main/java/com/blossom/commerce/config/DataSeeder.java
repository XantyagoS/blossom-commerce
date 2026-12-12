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
                        6_990L, 12, "arrangements"),
                product("Yellow Rose Bouquet", "A dozen yellow roses with baby's breath",
                        5_890L, 20, "bouquets"),
                product("Mixed Tulip Bouquet", "Fifteen tulips in spring colors",
                        4_990L, 18, "bouquets"),
                product("Hydrangea Bouquet", "Three blue hydrangea heads with ruscus",
                        7_490L, 10, "bouquets"),
                product("Ranunculus Bouquet", "Ten soft-pink ranunculus, hand-tied",
                        6_290L, 9, "bouquets"),
                product("Calla Lily Bouquet", "Seven white calla lilies with a satin ribbon",
                        8_490L, 7, "bouquets"),
                product("Daisy Posy", "Small posy of white and yellow daisies",
                        2_790L, 35, "bouquets"),
                product("Bridal Peony Bouquet", "Ivory peonies and garden roses for weddings",
                        12_990L, 4, "bouquets"),
                product("Peace Lily", "Low-maintenance peace lily in a 6-inch pot",
                        3_490L, 22, "plants"),
                product("Snake Plant", "Hardy snake plant in a woven basket",
                        3_990L, 28, "plants"),
                product("Monstera Deliciosa", "Medium monstera in a ceramic planter",
                        5_490L, 14, "plants"),
                product("Fiddle Leaf Fig", "Three-foot fiddle leaf fig tree",
                        8_990L, 6, "plants"),
                product("Pothos Hanging Basket", "Trailing golden pothos in a hanging basket",
                        2_890L, 25, "plants"),
                product("Bonsai Juniper", "Five-year-old juniper bonsai with tray",
                        6_490L, 5, "plants"),
                product("Rose Hat Box", "Red roses arranged in a round keepsake box",
                        9_490L, 11, "arrangements"),
                product("Orchid Centerpiece", "Low table centerpiece of orchids and moss",
                        10_990L, 6, "arrangements"),
                product("Sympathy Wreath", "Classic white wreath of lilies and roses",
                        14_990L, 3, "arrangements"),
                product("Garden Tea Cup", "Seasonal blooms arranged in a vintage tea cup",
                        3_290L, 16, "arrangements"),
                product("Autumn Harvest Arrangement", "Sunflowers, mums and wheat in a wooden crate",
                        7_790L, 9, "arrangements"),
                product("Lavender Sachet Set", "Three dried lavender sachets in linen",
                        1_490L, 60, "gifts"),
                product("Rose Scented Candle", "Soy candle with rose and peony notes",
                        2_290L, 40, "gifts"),
                product("Flower Seed Kit", "Ten packets of easy-grow flower seeds",
                        1_990L, 45, "gifts"),
                product("Glass Bud Vase Trio", "Three hand-blown glass bud vases",
                        3_690L, 20, "gifts"));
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
