package com.blossom.commerce.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.blossom.commerce.IntegrationTest;
import com.blossom.commerce.support.TestUsers;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestUsers testUsers;

    private String admin;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        admin = testUsers.adminBearer();
    }

    @Test
    void createReturns201WithLocationAndMoney() throws Exception {
        mockMvc.perform(post("/api/products").header(AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Red Rose Bouquet", 129_900L, 10, "bouquets")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/products/\\d+$")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Red Rose Bouquet"))
                .andExpect(jsonPath("$.price.amount").value(129_900))
                .andExpect(jsonPath("$.price.currency").value("USD"))
                .andExpect(jsonPath("$.price.decimals").value(2))
                .andExpect(jsonPath("$.stock").value(10))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void readingTheCatalogIsPublic() throws Exception {
        long id = createProduct("Public Bouquet", 1_000L, 1, null);

        mockMvc.perform(get("/api/products")).andExpect(status().isOk());
        mockMvc.perform(get("/api/products/{id}", id)).andExpect(status().isOk());
    }

    @Test
    void writingWithoutTokenReturns401() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Roses", 1_000L, 1, null)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Authentication required"))
                .andExpect(jsonPath("$.path").value("/api/products"));
    }

    @Test
    void writingAsCustomerReturns403() throws Exception {
        long id = createProduct("Admin Only", 1_000L, 1, null);
        String customer = testUsers.customerBearer();

        mockMvc.perform(post("/api/products").header(AUTHORIZATION, customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Roses", 1_000L, 1, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action"));
        mockMvc.perform(delete("/api/products/{id}", id).header(AUTHORIZATION, customer))
                .andExpect(status().isForbidden());
    }

    @Test
    void writingWithInvalidTokenReturns401() throws Exception {
        mockMvc.perform(delete("/api/products/{id}", 1).header(AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid or expired access token"));
    }

    @Test
    void createWithInvalidBodyReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/products").header(AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"price\":0,\"stock\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/products"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("name")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("price")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("stock")));
    }

    @Test
    void createWithDecimalPriceReturns400() throws Exception {
        mockMvc.perform(post("/api/products").header(AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Roses\",\"price\":64.90,\"stock\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("price"))
                .andExpect(jsonPath("$.errors[0].message").value("must be a valid Long"));
    }

    @Test
    void createWithMalformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/products").header(AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body is not valid JSON"));
    }

    @Test
    void getReturnsProduct() throws Exception {
        long id = createProduct("White Orchid", 89_500L, 5, "plants");

        mockMvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("White Orchid"))
                .andExpect(jsonPath("$.price.amount").value(89_500));
    }

    @Test
    void getMissingReturns404() throws Exception {
        mockMvc.perform(get("/api/products/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Product with id 999999 not found"));
    }

    @Test
    void getWithNonNumericIdReturns400() throws Exception {
        mockMvc.perform(get("/api/products/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void listFiltersByNameAndCategoryAndPaginates() throws Exception {
        createProduct("Pink Tulip Box", 1_000L, 1, "arrangements");
        createProduct("Yellow Tulip Box", 1_100L, 1, "arrangements");
        createProduct("Mini Succulent", 1_200L, 1, "succulents");

        mockMvc.perform(get("/api/products").param("q", "tulip"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/products").param("category", "SUCCULENTS"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("Mini Succulent"));

        mockMvc.perform(get("/api/products").param("size", "2").param("page", "1").param("sort", "price,desc"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Pink Tulip Box"));
    }

    @Test
    void listWithUnknownSortPropertyReturns400() throws Exception {
        mockMvc.perform(get("/api/products").param("sort", "nope"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void listRejectsSortingByInternalFields() throws Exception {
        mockMvc.perform(get("/api/products").param("sort", "version,desc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cannot sort by property 'version'; allowed: "
                        + "category, createdAt, id, name, price, stock, updatedAt"));
    }

    @Test
    void listFiltersByInclusivePriceRange() throws Exception {
        createProduct("Cheap Daisy", 1_000L, 1, "range-test");
        createProduct("Mid Lily", 2_500L, 1, "range-test");
        createProduct("Pricey Orchid", 5_000L, 1, "range-test");

        mockMvc.perform(get("/api/products").param("category", "range-test")
                        .param("minPrice", "2500").param("maxPrice", "5000").param("sort", "price"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].name", contains("Mid Lily", "Pricey Orchid")));

        mockMvc.perform(get("/api/products").param("category", "range-test").param("maxPrice", "2499"))
                .andExpect(jsonPath("$.content[*].name", contains("Cheap Daisy")));

        mockMvc.perform(get("/api/products").param("category", "range-test").param("minPrice", "5001"))
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void listWithInvalidPriceRangeReturns400() throws Exception {
        mockMvc.perform(get("/api/products").param("minPrice", "5000").param("maxPrice", "1000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("minPrice must not be greater than maxPrice"));

        mockMvc.perform(get("/api/products").param("minPrice", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("minPrice"));
    }

    @Test
    void categoriesAreDistinctLowerCasedSortedAndPublic() throws Exception {
        createProduct("A", 1_000L, 1, "Plants");
        createProduct("B", 1_000L, 1, "plants");
        createProduct("C", 1_000L, 1, "bouquets");
        createProduct("D", 1_000L, 1, null);

        mockMvc.perform(get("/api/products/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", contains("bouquets", "plants")));
    }

    @Test
    void updateReplacesProduct() throws Exception {
        long id = createProduct("Sunflower Bouquet", 64_900L, 30, "seasonal");

        mockMvc.perform(put("/api/products/{id}", id).header(AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Sunflower Bouquet XL", 74_900L, 12, "seasonal")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sunflower Bouquet XL"))
                .andExpect(jsonPath("$.price.amount").value(74_900))
                .andExpect(jsonPath("$.stock").value(12));
    }

    @Test
    void updateMissingReturns404() throws Exception {
        mockMvc.perform(put("/api/products/{id}", 999_999).header(AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("X", 100L, 1, null)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteRemovesProduct() throws Exception {
        long id = createProduct("Lavender Pot", 19_900L, 50, "arrangements");

        mockMvc.perform(delete("/api/products/{id}", id).header(AUTHORIZATION, admin)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/products/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void deleteMissingReturns404() throws Exception {
        mockMvc.perform(delete("/api/products/{id}", 999_999).header(AUTHORIZATION, admin)).andExpect(status().isNotFound());
    }

    private long createProduct(String name, long price, int stock, String category) throws Exception {
        String body = mockMvc.perform(post("/api/products").header(AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(name, price, stock, category)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private String productJson(String name, long price, int stock, String category) throws Exception {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("description", "Description of " + name);
        map.put("price", price);
        map.put("stock", stock);
        map.put("category", category);
        return objectMapper.writeValueAsString(map);
    }
}
