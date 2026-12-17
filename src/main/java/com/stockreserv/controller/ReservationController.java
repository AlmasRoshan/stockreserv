package com.stockreserv.controller;

import com.stockreserv.dto.ConfirmOrderRequest;
import com.stockreserv.dto.OrderResponse;
import com.stockreserv.dto.ReservationResponse;
import com.stockreserv.dto.ReserveStockRequest;
import com.stockreserv.service.StockReservationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final StockReservationService stockReservationService;

    public ReservationController(StockReservationService stockReservationService) {
        this.stockReservationService = stockReservationService;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> reserve(@Valid @RequestBody ReserveStockRequest request) {
        long ttl = request.ttlMinutes() != null ? request.ttlMinutes() : 15L;
        var reservation = stockReservationService.reserveStock(request.productId(), request.quantity(), ttl);
        return ResponseEntity.status(HttpStatus.CREATED).body(ReservationResponse.from(reservation));
    }

    @PostMapping("/{id}/confirm")
    public ResponseEntity<OrderResponse> confirm(
            @PathVariable Long id,
            @Valid @RequestBody ConfirmOrderRequest request) {
        var order = stockReservationService.confirmOrder(id, request.customerReference());
        return ResponseEntity.ok(OrderResponse.from(order));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ReservationResponse> cancel(@PathVariable Long id) {
        var reservation = stockReservationService.cancelReservation(id);
        return ResponseEntity.ok(ReservationResponse.from(reservation));
    }
}
