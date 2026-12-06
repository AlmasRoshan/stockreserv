package com.stockreserv.dto;

import com.stockreserv.entity.Reservation;
import com.stockreserv.entity.ReservationStatus;
import java.time.Instant;

public record ReservationResponse(
        Long id,
        Long productId,
        int quantity,
        ReservationStatus status,
        Instant expiresAt,
        Instant createdAt
) {
    public static ReservationResponse from(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getProduct().getId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getExpiresAt(),
                reservation.getCreatedAt()
        );
    }
}