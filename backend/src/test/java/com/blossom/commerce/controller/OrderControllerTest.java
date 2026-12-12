package com.blossom.commerce.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.blossom.commerce.IntegrationTest;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.model.Role;
import com.blossom.commerce.model.User;
import com.blossom.commerce.repository.ProductRepository;
import com.blossom.commerce.support.TestUsers;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private EntityManager entityManager;

    private User anaUser;
    private String ana;
    private String luis;
    private String admin;
    private Long rosesId;
    private Long tulipsId;

    @BeforeEach
    void setUp() {
        anaUser = testUsers.create("ana@example.com", Role.CUSTOMER);
        ana = testUsers.bearer(anaUser);
        luis = testUsers.bearer(testUsers.create("luis@example.com", Role.CUSTOMER));
        admin = testUsers.adminBearer();
        rosesId = saveProduct("Roses", 1_000L, 5);
        tulipsId = saveProduct("Tulips", 750L, 10);
    }

    @Test
    void ordersRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void checkoutCreatesOrderForCurrentUserUpdatesStockAndEmptiesCart() throws Exception {
        fillCart(ana, Map.of(rosesId, 2, tulipsId, 4));

        checkout(ana)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/orders/\\d+$")))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.customerId").value(anaUser.getId()))
                .andExpect(jsonPath("$.customerEmail").value("ana@example.com"))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.totalItems").value(6))
                .andExpect(jsonPath("$.total.amount").value(5_000))
                .andExpect(jsonPath("$.total.currency").value("USD"))
                .andExpect(jsonPath("$.total.decimals").value(2));

        mockMvc.perform(get("/api/products/{id}", rosesId)).andExpect(jsonPath("$.stock").value(3));
        mockMvc.perform(get("/api/products/{id}", tulipsId)).andExpect(jsonPath("$.stock").value(6));
        mockMvc.perform(get("/api/cart").header(AUTHORIZATION, ana)).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void orderKeepsPriceSnapshotAfterProductChangesOrIsDeleted() throws Exception {
        fillCart(ana, Map.of(rosesId, 1));
        long orderId = placeOrder(ana);

        Product roses = productRepository.findById(rosesId).orElseThrow();
        roses.setPrice(9_900L);
        productRepository.saveAndFlush(roses);
        entityManager.clear();

        mockMvc.perform(get("/api/orders/{id}", orderId).header(AUTHORIZATION, ana))
                .andExpect(jsonPath("$.items[0].productId").value(rosesId))
                .andExpect(jsonPath("$.items[0].unitPrice.amount").value(1_000));

        mockMvc.perform(delete("/api/products/{id}", rosesId).header(AUTHORIZATION, admin))
                .andExpect(status().isNoContent());
        entityManager.flush();
        entityManager.clear();

        // The link to the product is gone (ON DELETE SET NULL); the snapshot stays.
        mockMvc.perform(get("/api/orders/{id}", orderId).header(AUTHORIZATION, ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productId").value(nullValue()))
                .andExpect(jsonPath("$.items[0].productName").value("Roses"))
                .andExpect(jsonPath("$.items[0].unitPrice.amount").value(1_000))
                .andExpect(jsonPath("$.total.amount").value(1_000));
    }

    @Test
    void ordersCanBePlacedWithItemsWithoutUsingTheCart() throws Exception {
        fillCart(ana, Map.of(tulipsId, 1));

        mockMvc.perform(post("/api/orders").header(AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":\"1 Main St\",\"items\":["
                                + "{\"productId\":" + rosesId + ",\"quantity\":2},"
                                + "{\"productId\":" + tulipsId + ",\"quantity\":3}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].productId").value(rosesId))
                .andExpect(jsonPath("$.totalItems").value(5))
                .andExpect(jsonPath("$.total.amount").value(4_250));

        mockMvc.perform(get("/api/products/{id}", rosesId)).andExpect(jsonPath("$.stock").value(3));
        mockMvc.perform(get("/api/cart").header(AUTHORIZATION, ana)).andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void orderWithInvalidItemsReturns400() throws Exception {
        mockMvc.perform(post("/api/orders").header(AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":\"1 Main St\",\"items\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("items"));

        mockMvc.perform(post("/api/orders").header(AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":\"1 Main St\",\"items\":[{\"productId\":" + rosesId
                                + ",\"quantity\":0}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("items[0].quantity"));
    }

    @Test
    void orderWithUnknownProductReturns404() throws Exception {
        mockMvc.perform(post("/api/orders").header(AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":\"1 Main St\",\"items\":[{\"productId\":999999,\"quantity\":1}]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Product with id 999999 not found"));
    }

    @Test
    void listRejectsSortingByFieldsOutsideTheWhitelist() throws Exception {
        mockMvc.perform(get("/api/orders").header(AUTHORIZATION, ana).param("sort", "version"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/orders").header(AUTHORIZATION, ana).param("sort", "total,desc"))
                .andExpect(status().isOk());
    }

    @Test
    void checkoutWithEmptyCartReturns422() throws Exception {
        checkout(ana)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void checkoutWhenStockDroppedReturns409AndKeepsCart() throws Exception {
        fillCart(ana, Map.of(rosesId, 3));
        Product roses = productRepository.findById(rosesId).orElseThrow();
        roses.setStock(2);
        productRepository.saveAndFlush(roses);

        checkout(ana)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Insufficient stock for 'Roses': requested 3, available 2"));

        mockMvc.perform(get("/api/cart").header(AUTHORIZATION, ana)).andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void checkoutWithoutShippingAddressReturns400() throws Exception {
        mockMvc.perform(post("/api/orders").header(AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("shippingAddress"));
    }

    @Test
    void customersOnlySeeTheirOwnOrdersAndAdminSeesAll() throws Exception {
        fillCart(ana, Map.of(rosesId, 1));
        long anaFirst = placeOrder(ana);
        fillCart(luis, Map.of(tulipsId, 1));
        long luisOrder = placeOrder(luis);
        fillCart(ana, Map.of(tulipsId, 2));
        long anaSecond = placeOrder(ana);

        mockMvc.perform(get("/api/orders").header(AUTHORIZATION, ana).param("email", "luis@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(anaSecond))
                .andExpect(jsonPath("$.content[1].id").value(anaFirst));

        mockMvc.perform(get("/api/orders/{id}", luisOrder).header(AUTHORIZATION, ana))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/orders").header(AUTHORIZATION, admin))
                .andExpect(jsonPath("$.totalElements").value(3));
        mockMvc.perform(get("/api/orders").header(AUTHORIZATION, admin).param("email", "LUIS@example.com"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(luisOrder));
        mockMvc.perform(get("/api/orders/{id}", luisOrder).header(AUTHORIZATION, admin))
                .andExpect(status().isOk());
    }

    @Test
    void payMovesOrderToPaidAndRejectsSecondPayment() throws Exception {
        fillCart(ana, Map.of(rosesId, 2));
        long orderId = placeOrder(ana);

        mockMvc.perform(get("/api/orders/{id}", orderId).header(AUTHORIZATION, ana))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.payment").doesNotExist());

        pay(ana, orderId, "CREDIT_CARD", 2_000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.payment.method").value("CREDIT_CARD"))
                .andExpect(jsonPath("$.payment.reference", matchesPattern("PAY-[0-9A-F]{16}")))
                .andExpect(jsonPath("$.payment.paidAt").isNotEmpty());

        pay(ana, orderId, "CREDIT_CARD", 2_000)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Order " + orderId + " cannot be paid because it is PAID"));
    }

    @Test
    void onlyTheOwnerCanPay() throws Exception {
        fillCart(ana, Map.of(rosesId, 1));
        long orderId = placeOrder(ana);

        pay(luis, orderId, "CREDIT_CARD", 1_000).andExpect(status().isNotFound());
        pay(admin, orderId, "CREDIT_CARD", 1_000).andExpect(status().isNotFound());

        mockMvc.perform(get("/api/orders/{id}", orderId).header(AUTHORIZATION, ana))
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    void payWithWrongAmountReturns422() throws Exception {
        fillCart(ana, Map.of(rosesId, 1));
        long orderId = placeOrder(ana);

        pay(ana, orderId, "DEBIT_CARD", 999)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Payment amount 999 does not match order total 1000"));
    }

    @Test
    void payWithInvalidMethodReturns400() throws Exception {
        fillCart(ana, Map.of(rosesId, 1));
        long orderId = placeOrder(ana);

        pay(ana, orderId, "BITCOIN", 1_000)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("method"));

        mockMvc.perform(post("/api/orders/{id}/payment", orderId).header(AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)));
    }

    @Test
    void unknownOrderReturns404() throws Exception {
        mockMvc.perform(get("/api/orders/{id}", 999_999).header(AUTHORIZATION, ana))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order with id 999999 not found"));
        pay(ana, 999_999L, "CREDIT_CARD", 1_000).andExpect(status().isNotFound());
    }

    private ResultActions checkout(String token) throws Exception {
        return mockMvc.perform(post("/api/orders").header(AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"shippingAddress\":\"1 Main St, Springfield\"}"));
    }

    private long placeOrder(String token) throws Exception {
        String body = checkout(token).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private ResultActions pay(String token, long orderId, String method, long amount) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("method", method);
        body.put("amount", amount);
        return mockMvc.perform(post("/api/orders/{id}/payment", orderId).header(AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private void fillCart(String token, Map<Long, Integer> items) throws Exception {
        for (Map.Entry<Long, Integer> entry : items.entrySet()) {
            mockMvc.perform(post("/api/cart/items").header(AUTHORIZATION, token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"productId\":" + entry.getKey() + ",\"quantity\":" + entry.getValue() + "}"))
                    .andExpect(status().isOk());
        }
    }

    private Long saveProduct(String name, long price, int stock) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(price);
        product.setStock(stock);
        return productRepository.save(product).getId();
    }
}
