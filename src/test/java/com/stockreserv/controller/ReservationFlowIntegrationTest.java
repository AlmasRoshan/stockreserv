package com.stockreserv.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.stockreserv.entity.AppUser;
import com.stockreserv.repository.AppUserRepository;
import com.stockreserv.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReservationFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String obtainToken() {
        String username = "adminuser";
        userRepository.findByUsername(username).orElseGet(() ->
                userRepository.save(new AppUser(username, passwordEncoder.encode("password123"), "ADMIN")));
        return jwtService.generateToken(username);
    }

    @Test
    void endToEndProductReserveConfirmAndCheckStock() throws Exception {
        String token = obtainToken();

        String createBody = """
                {
                  "sku": "SKU-LAPTOP-1",
                  "name": "Developer Laptop",
                  "totalStock": 10
                }
                """;

        String createdJson = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableStock").value(10))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number idNum = JsonPath.read(createdJson, "$.id");
        long productId = idNum.longValue();

        String reserveBody = """
                {
                  "productId": %d,
                  "quantity": 3,
                  "ttlMinutes": 15
                }
                """.formatted(productId);

        String reservedJson = mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reserveBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number resIdNum = JsonPath.read(reservedJson, "$.id");
        long reservationId = resIdNum.longValue();

        mockMvc.perform(post("/api/reservations/" + reservationId + "/confirm")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerReference\":\"ORD-REF-100\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CREATED"));

        mockMvc.perform(get("/api/products/" + productId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStock").value(7))
                .andExpect(jsonPath("$.reservedStock").value(0))
                .andExpect(jsonPath("$.availableStock").value(7));

        mockMvc.perform(get("/api/products/" + productId + "/movements")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void reservesWithDefaultTtlAndCancelsReservation() throws Exception {
        String token = obtainToken();

        String createBody = """
                {
                  "sku": "SKU-MONITOR-1",
                  "name": "4K Monitor",
                  "totalStock": 8
                }
                """;

        String createdJson = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        long productId = ((Number) JsonPath.read(createdJson, "$.id")).longValue();

        String reserveBody = """
                {
                  "productId": %d,
                  "quantity": 2
                }
                """.formatted(productId);

        String reservedJson = mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reserveBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        long reservationId = ((Number) JsonPath.read(reservedJson, "$.id")).longValue();

        mockMvc.perform(post("/api/reservations/" + reservationId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(post("/api/products/reservations/expire")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiredCount").exists());
    }

    @Test
    void handlesValidationConflictAndNotFoundResponses() throws Exception {
        String token = obtainToken();

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"quantity\":0}"))
                .andExpect(status().isBadRequest());

        String createBody = """
                {
                  "sku": "SKU-DUP-1",
                  "name": "Keyboard",
                  "totalStock": 5
                }
                """;

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/products/999999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }
}
