package com.stockreserv.dto;

import com.stockreserv.entity.StockMovement;
import java.time.Instant;

public record StockMovementResponse(
        Long id,
        Long productId,
        int delta,
        String movementType,
        String referenceId,
        Instant createdAt
) {
    public static StockMovementResponse from(StockMovement movement) {
        return new StockMovementResponse(
                movement.getId(),
                movement.getProduct().getId(),
                movement.getDelta(),
                movement.getMovementType(),
                movement.getReferenceId(),
                movement.getCreatedAt()
        );
    }
}