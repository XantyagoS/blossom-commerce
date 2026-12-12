package com.blossom.commerce.controller;

import static org.hamcrest.Matchers.hasItems;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.blossom.commerce.IntegrationTest;
import com.blossom.commerce.model.Role;
import com.blossom.commerce.model.User;
import com.blossom.commerce.security.TokenService;
import com.blossom.commerce.support.TestUsers;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Test
    void registerCreatesCustomerAndReturnsUsableToken() throws Exception {
        String body = register("Ana Smith", "Ana@Example.com", "s3cure-passw0rd")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("ana@example.com"))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(body).get("accessToken").asText();

        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana Smith"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void registerCannotGrantAdminRole() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Mallory", "email", "mallory@example.com",
                                "password", "s3cure-passw0rd", "role", "ADMIN"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"));
    }

    @Test
    void registerDuplicateEmailReturns409() throws Exception {
        register("Ana", "ana@example.com", "s3cure-passw0rd").andExpect(status().isCreated());

        register("Ana 2", "ANA@example.com", "another-passw0rd")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email ana@example.com is already registered"));
    }

    @Test
    void registerWithInvalidDataReturns400() throws Exception {
        register("", "not-an-email", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItems("name", "email", "password")));
    }

    @Test
    void loginReturnsTokenForValidCredentials() throws Exception {
        User user = testUsers.create("luis@example.com", Role.CUSTOMER);

        login("LUIS@example.com", TestUsers.PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(user.getId()));
    }

    @Test
    void loginWithWrongPasswordOrUnknownEmailReturnsSame401() throws Exception {
        testUsers.create("luis@example.com", Role.CUSTOMER);

        login("luis@example.com", "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
        login("nobody@example.com", "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void meRequiresValidToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication required"));

        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer garbage"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid or expired access token"));
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        User user = testUsers.customer();
        Instant past = Instant.now().minusSeconds(3_600);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("blossom-commerce")
                .subject(String.valueOf(user.getId()))
                .issuedAt(past.minusSeconds(60))
                .expiresAt(past)
                .claim(TokenService.EMAIL_CLAIM, user.getEmail())
                .claim(TokenService.ROLES_CLAIM, List.of("CUSTOMER"))
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        mockMvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid or expired access token"));
    }

    private ResultActions register(String name, String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", name, "email", email, "password", password))));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))));
    }
}
