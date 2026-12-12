package com.blossom.commerce.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.blossom.commerce.IntegrationTest;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.ProductRepository;
import com.blossom.commerce.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

@IntegrationTest
class CartControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private ProductRepository productRepository;

    private String ana;
    private Long diverId;
    private Long chronoId;

    @BeforeEach
    void setUp() {
        ana = testUsers.customerBearer();
        diverId = saveProduct("Diver", 1_000L, 5);
        chronoId = saveProduct("Chronograph", 750L, 10);
    }

    @Test
    void cartRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication required"));
        mockMvc.perform(post("/api/cart/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"quantity\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void firstAccessReturnsEmptyCart() throws Exception {
        mockMvc.perform(get("/api/cart").header(AUTHORIZATION, ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.subtotal.amount").value(0))
                .andExpect(jsonPath("$.subtotal.currency").value("USD"));
    }

    @Test
    void fullCartFlow() throws Exception {
        mockMvc.perform(addItem(ana, diverId, 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].productName").value("Diver"))
                .andExpect(jsonPath("$.items[0].unitPrice.amount").value(1_000))
                .andExpect(jsonPath("$.items[0].lineTotal.amount").value(2_000));

        mockMvc.perform(addItem(ana, chronoId, 2)).andExpect(status().isOk());
        mockMvc.perform(addItem(ana, diverId, 1))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.totalItems").value(5))
                .andExpect(jsonPath("$.subtotal.amount").value(4_500));

        mockMvc.perform(put("/api/cart/items/{productId}", chronoId).header(AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[1].quantity").value(4))
                .andExpect(jsonPath("$.subtotal.amount").value(6_000));

        mockMvc.perform(delete("/api/cart/items/{productId}", diverId).header(AUTHORIZATION, ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].productId").value(chronoId));

        mockMvc.perform(get("/api/cart").header(AUTHORIZATION, ana))
                .andExpect(jsonPath("$.totalItems").value(4));

        mockMvc.perform(delete("/api/cart/items").header(AUTHORIZATION, ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void eachUserHasTheirOwnCart() throws Exception {
        String luis = testUsers.customerBearer();
        mockMvc.perform(addItem(ana, diverId, 2)).andExpect(status().isOk());

        mockMvc.perform(get("/api/cart").header(AUTHORIZATION, luis))
                .andExpect(jsonPath("$.items", hasSize(0)));
        mockMvc.perform(get("/api/cart").header(AUTHORIZATION, ana))
                .andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void addItemBeyondStockReturns409() throws Exception {
        mockMvc.perform(addItem(ana, diverId, 6))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Insufficient stock for 'Diver': requested 6, available 5"));
    }

    @Test
    void addItemWithInvalidQuantityReturns400() throws Exception {
        mockMvc.perform(post("/api/cart/items").header(AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":null,\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)));
    }

    @Test
    void addUnknownProductReturns404() throws Exception {
        mockMvc.perform(addItem(ana, 999_999L, 1)).andExpect(status().isNotFound());
    }

    @Test
    void updateItemNotInCartReturns404() throws Exception {
        mockMvc.perform(put("/api/cart/items/{productId}", diverId).header(AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Product " + diverId + " is not in the cart"));
    }

    @Test
    void deletingProductRemovesItFromCarts() throws Exception {
        mockMvc.perform(addItem(ana, diverId, 1)).andExpect(status().isOk());
        mockMvc.perform(addItem(ana, chronoId, 1)).andExpect(status().isOk());

        mockMvc.perform(delete("/api/products/{id}", diverId).header(AUTHORIZATION, testUsers.adminBearer()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/cart").header(AUTHORIZATION, ana))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].productId").value(chronoId));
    }

    private RequestBuilder addItem(String token, Long productId, int qty) {
        return post("/api/cart/items").header(AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + productId + ",\"quantity\":" + qty + "}");
    }

    private Long saveProduct(String name, long price, int stock) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(price);
        product.setStock(stock);
        return productRepository.save(product).getId();
    }
}
