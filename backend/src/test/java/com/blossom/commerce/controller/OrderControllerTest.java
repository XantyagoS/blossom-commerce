package com.blossom.commerce.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.ProductRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductRepository productRepository;

    private Long rosesId;
    private Long tulipsId;

    @BeforeEach
    void setUp() {
        rosesId = saveProduct("Rosas", "10.00", 5);
        tulipsId = saveProduct("Tulipanes", "7.50", 10);
    }

    @Test
    void checkoutCreatesOrderUpdatesStockAndEmptiesCart() throws Exception {
        String cartId = cartWith(Map.of(rosesId, 2, tulipsId, 4));

        checkout(cartId, "ana@example.com")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/orders/\\d+$")))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.customerName").value("Ana"))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.totalItems").value(6))
                .andExpect(jsonPath("$.total").value(50.00));

        mockMvc.perform(get("/api/products/{id}", rosesId)).andExpect(jsonPath("$.stock").value(3));
        mockMvc.perform(get("/api/products/{id}", tulipsId)).andExpect(jsonPath("$.stock").value(6));
        mockMvc.perform(get("/api/carts/{id}", cartId)).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void orderKeepsPriceSnapshotAfterProductChangesOrIsDeleted() throws Exception {
        long orderId = placeOrder(cartWith(Map.of(rosesId, 1)), "ana@example.com");

        Product roses = productRepository.findById(rosesId).orElseThrow();
        roses.setPrice(new BigDecimal("99.00"));
        productRepository.saveAndFlush(roses);
        mockMvc.perform(delete("/api/products/{id}", rosesId)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/orders/{id}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productId").value(rosesId))
                .andExpect(jsonPath("$.items[0].productName").value("Rosas"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(10.00))
                .andExpect(jsonPath("$.total").value(10.00));
    }

    @Test
    void checkoutWithEmptyCartReturns422() throws Exception {
        String cartId = cartWith(Map.of());

        checkout(cartId, "ana@example.com")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void checkoutWhenStockDroppedReturns409AndKeepsCart() throws Exception {
        String cartId = cartWith(Map.of(rosesId, 3));
        Product roses = productRepository.findById(rosesId).orElseThrow();
        roses.setStock(2);
        productRepository.saveAndFlush(roses);

        checkout(cartId, "ana@example.com")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Stock insuficiente para 'Rosas': solicitado 3, disponible 2"));

        mockMvc.perform(get("/api/carts/{id}", cartId)).andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void checkoutWithUnknownCartReturns404() throws Exception {
        checkout(UUID.randomUUID().toString(), "ana@example.com").andExpect(status().isNotFound());
    }

    @Test
    void checkoutWithInvalidBodyReturns400() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerName\":\"\",\"customerEmail\":\"no-es-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("cartId")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("customerName")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("customerEmail")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("shippingAddress")));
    }

    @Test
    void listOrdersFiltersByEmailNewestFirst() throws Exception {
        long first = placeOrder(cartWith(Map.of(rosesId, 1)), "ana@example.com");
        placeOrder(cartWith(Map.of(tulipsId, 1)), "luis@example.com");
        long third = placeOrder(cartWith(Map.of(tulipsId, 2)), "ana@example.com");

        mockMvc.perform(get("/api/orders").param("email", "ANA@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(third))
                .andExpect(jsonPath("$.content[1].id").value(first));

        mockMvc.perform(get("/api/orders"))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void getUnknownOrderReturns404() throws Exception {
        mockMvc.perform(get("/api/orders/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Pedido con id 999999 no existe"));
    }

    private ResultActions checkout(String cartId, String email) throws Exception {
        Map<String, Object> body = Map.of(
                "cartId", cartId,
                "customerName", "Ana",
                "customerEmail", email,
                "shippingAddress", "Calle 1 # 2-3, Bogotá");
        return mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private long placeOrder(String cartId, String email) throws Exception {
        String body = checkout(cartId, email).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private String cartWith(Map<Long, Integer> items) throws Exception {
        String body = mockMvc.perform(post("/api/carts")).andReturn().getResponse().getContentAsString();
        String cartId = objectMapper.readTree(body).get("id").asText();
        for (Map.Entry<Long, Integer> entry : items.entrySet()) {
            mockMvc.perform(post("/api/carts/{cartId}/items", cartId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"productId\":" + entry.getKey() + ",\"quantity\":" + entry.getValue() + "}"))
                    .andExpect(status().isOk());
        }
        return cartId;
    }

    private Long saveProduct(String name, String price, int stock) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStock(stock);
        return productRepository.save(product).getId();
    }
}
