package com.stockreserv.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReservationFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void endToEndProductReserveConfirmAndCheckStock() throws Exception {
        String createBody = """
                {
                  "sku": "SKU-LAPTOP-1",
                  "name": "Developer Laptop",
                  "totalStock": 10
                }
                """;

        String createdJson = mockMvc.perform(post("/api/products")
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
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerReference\":\"ORD-REF-100\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CREATED"));

        mockMvc.perform(get("/api/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStock").value(7))
                .andExpect(jsonPath("$.reservedStock").value(0))
                .andExpect(jsonPath("$.availableStock").value(7));
    }

    @Test
    void returnsBadRequestOnInvalidQuantity() throws Exception {
        mockMvc.perform(post("/api/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":1,\"quantity\":0}"))
                .andExpect(status().isBadRequest());
    }
}