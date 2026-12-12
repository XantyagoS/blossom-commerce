package com.blossom.commerce.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.ProductRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CartControllerTest {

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
    void createReturns201WithEmptyCart() throws Exception {
        mockMvc.perform(post("/api/carts"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/carts/[0-9a-f-]{36}$")))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.subtotal").value(0));
    }

    @Test
    void fullCartFlow() throws Exception {
        String cartId = createCart();

        mockMvc.perform(addItem(cartId, rosesId, 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].productName").value("Rosas"))
                .andExpect(jsonPath("$.items[0].lineTotal").value(20.00));

        mockMvc.perform(addItem(cartId, tulipsId, 2)).andExpect(status().isOk());
        mockMvc.perform(addItem(cartId, rosesId, 1))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.totalItems").value(5))
                .andExpect(jsonPath("$.subtotal").value(45.00));

        mockMvc.perform(put("/api/carts/{cartId}/items/{productId}", cartId, tulipsId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[1].quantity").value(4))
                .andExpect(jsonPath("$.subtotal").value(60.00));

        mockMvc.perform(delete("/api/carts/{cartId}/items/{productId}", cartId, rosesId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].productId").value(tulipsId));

        mockMvc.perform(get("/api/carts/{cartId}", cartId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(4));

        mockMvc.perform(delete("/api/carts/{cartId}/items", cartId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void addItemBeyondStockReturns409() throws Exception {
        String cartId = createCart();

        mockMvc.perform(addItem(cartId, rosesId, 6))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Stock insuficiente para 'Rosas': solicitado 6, disponible 5"));
    }

    @Test
    void addItemWithInvalidQuantityReturns400() throws Exception {
        String cartId = createCart();

        mockMvc.perform(post("/api/carts/{cartId}/items", cartId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":null,\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)));
    }

    @Test
    void addUnknownProductReturns404() throws Exception {
        String cartId = createCart();

        mockMvc.perform(addItem(cartId, 999_999L, 1)).andExpect(status().isNotFound());
    }

    @Test
    void updateItemNotInCartReturns404() throws Exception {
        String cartId = createCart();

        mockMvc.perform(put("/api/carts/{cartId}/items/{productId}", cartId, rosesId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownCartReturns404() throws Exception {
        mockMvc.perform(get("/api/carts/{cartId}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("Carrito con id")));
    }

    @Test
    void malformedCartIdReturns400() throws Exception {
        mockMvc.perform(get("/api/carts/not-a-uuid")).andExpect(status().isBadRequest());
    }

    @Test
    void deletingProductRemovesItFromCarts() throws Exception {
        String cartId = createCart();
        mockMvc.perform(addItem(cartId, rosesId, 1)).andExpect(status().isOk());
        mockMvc.perform(addItem(cartId, tulipsId, 1)).andExpect(status().isOk());

        mockMvc.perform(delete("/api/products/{id}", rosesId)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/carts/{cartId}", cartId))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].productId").value(tulipsId));
    }

    private String createCart() throws Exception {
        String body = mockMvc.perform(post("/api/carts"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    private org.springframework.test.web.servlet.RequestBuilder addItem(String cartId, Long productId, int qty) {
        return post("/api/carts/{cartId}/items", cartId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + productId + ",\"quantity\":" + qty + "}");
    }

    private Long saveProduct(String name, String price, int stock) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStock(stock);
        return productRepository.save(product).getId();
    }
}
