package com.blossom.commerce.config;

import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Carga un catálogo de ejemplo cuando la base está vacía (desactivable con app.seed.enabled=false).
 * Se ejecuta al terminar de crear los beans, antes de que el servidor web acepte peticiones.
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
                product("Ramo de rosas rojas", "Doce rosas rojas frescas con follaje", "89900.00", 25, "ramos"),
                product("Orquídea phalaenopsis", "Orquídea blanca en matera de cerámica", "129900.00", 10, "plantas"),
                product("Girasoles de temporada", "Bouquet de seis girasoles", "64900.00", 30, "ramos"),
                product("Suculenta mini", "Suculenta en matera de barro", "19900.00", 50, "plantas"),
                product("Caja de tulipanes", "Caja con nueve tulipanes surtidos", "109900.00", 15, "arreglos"));
        productRepository.saveAll(products);
        log.info("Catálogo de ejemplo cargado: {} productos", products.size());
    }

    private static Product product(String name, String description, String price, int stock, String category) {
        Product product = new Product();
        product.setName(name);
        product.setDescription(description);
        product.setPrice(new BigDecimal(price));
        product.setStock(stock);
        product.setCategory(category);
        return product;
    }
}
