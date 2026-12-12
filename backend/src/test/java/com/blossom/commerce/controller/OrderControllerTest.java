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

    private Long diverId;
    private Long chronoId;

    @BeforeEach
    void setUp() {
        diverId = saveProduct("Diver", 1_000L, 5);
        chronoId = saveProduct("Chronograph", 750L, 10);
    }

    @Test
    void checkoutCreatesOrderUpdatesStockAndEmptiesCart() throws Exception {
        String cartId = cartWith(Map.of(diverId, 2, chronoId, 4));

        checkout(cartId, "ana@example.com")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/orders/\\d+$")))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.customerName").value("Ana"))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.totalItems").value(6))
                .andExpect(jsonPath("$.total.amount").value(5_000))
                .andExpect(jsonPath("$.total.currency").value("USD"))
                .andExpect(jsonPath("$.total.decimals").value(2));

        mockMvc.perform(get("/api/products/{id}", diverId)).andExpect(jsonPath("$.stock").value(3));
        mockMvc.perform(get("/api/products/{id}", chronoId)).andExpect(jsonPath("$.stock").value(6));
        mockMvc.perform(get("/api/carts/{id}", cartId)).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void orderKeepsPriceSnapshotAfterProductChangesOrIsDeleted() throws Exception {
        long orderId = placeOrder(cartWith(Map.of(diverId, 1)), "ana@example.com");

        Product diver = productRepository.findById(diverId).orElseThrow();
        diver.setPrice(9_900L);
        productRepository.saveAndFlush(diver);
        mockMvc.perform(delete("/api/products/{id}", diverId)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/orders/{id}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productId").value(diverId))
                .andExpect(jsonPath("$.items[0].productName").value("Diver"))
                .andExpect(jsonPath("$.items[0].unitPrice.amount").value(1_000))
                .andExpect(jsonPath("$.total.amount").value(1_000));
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
        String cartId = cartWith(Map.of(diverId, 3));
        Product diver = productRepository.findById(diverId).orElseThrow();
        diver.setStock(2);
        productRepository.saveAndFlush(diver);

        checkout(cartId, "ana@example.com")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Insufficient stock for 'Diver': requested 3, available 2"));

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
        long first = placeOrder(cartWith(Map.of(diverId, 1)), "ana@example.com");
        placeOrder(cartWith(Map.of(chronoId, 1)), "luis@example.com");
        long third = placeOrder(cartWith(Map.of(chronoId, 2)), "ana@example.com");

        mockMvc.perform(get("/api/orders").param("email", "ANA@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(third))
                .andExpect(jsonPath("$.content[1].id").value(first));

        mockMvc.perform(get("/api/orders"))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void payMovesOrderToPaidAndRejectsSecondPayment() throws Exception {
        long orderId = placeOrder(cartWith(Map.of(diverId, 2)), "ana@example.com");

        mockMvc.perform(get("/api/orders/{id}", orderId))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.payment").doesNotExist());

        pay(orderId, "CREDIT_CARD", 2_000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.payment.method").value("CREDIT_CARD"))
                .andExpect(jsonPath("$.payment.reference", matchesPattern("PAY-[0-9A-F]{16}")))
                .andExpect(jsonPath("$.payment.paidAt").isNotEmpty());

        pay(orderId, "CREDIT_CARD", 2_000)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Order " + orderId + " cannot be paid because it is PAID"));
    }

    @Test
    void payWithWrongAmountReturns422() throws Exception {
        long orderId = placeOrder(cartWith(Map.of(diverId, 1)), "ana@example.com");

        pay(orderId, "DEBIT_CARD", 999)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Payment amount 999 does not match order total 1000"));

        mockMvc.perform(get("/api/orders/{id}", orderId)).andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    void payWithInvalidMethodReturns400() throws Exception {
        long orderId = placeOrder(cartWith(Map.of(diverId, 1)), "ana@example.com");

        pay(orderId, "BITCOIN", 1_000)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("method"));

        mockMvc.perform(post("/api/orders/{id}/payment", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)));
    }

    @Test
    void payUnknownOrderReturns404() throws Exception {
        pay(999_999L, "CREDIT_CARD", 1_000).andExpect(status().isNotFound());
    }

    @Test
    void getUnknownOrderReturns404() throws Exception {
        mockMvc.perform(get("/api/orders/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order with id 999999 not found"));
    }

    private ResultActions checkout(String cartId, String email) throws Exception {
        Map<String, Object> body = Map.of(
                "cartId", cartId,
                "customerName", "Ana",
                "customerEmail", email,
                "shippingAddress", "1 Main St, Springfield");
        return mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions pay(long orderId, String method, long amount) throws Exception {
        return mockMvc.perform(post("/api/orders/{id}/payment", orderId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"" + method + "\",\"amount\":" + amount + "}"));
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

    private Long saveProduct(String name, long price, int stock) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(price);
        product.setStock(stock);
        return productRepository.save(product).getId();
    }
}
