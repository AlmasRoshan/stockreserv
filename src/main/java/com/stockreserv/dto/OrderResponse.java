package com.stockreserv.dto;

import com.stockreserv.entity.Order;
import com.stockreserv.entity.OrderStatus;
import java.time.Instant;

public record OrderResponse(
        Long id,
        Long reservationId,
        String customerReference,
        OrderStatus status,
        Instant createdAt
) {
    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getReservationId(),
                order.getCustomerReference(),
                order.getStatus(),
                order.getCreatedAt()
        );
    }
}