package com.stockreserv.dto;

import com.stockreserv.entity.Product;

public record ProductResponse(
        Long id,
        String sku,
        String name,
        int totalStock,
        int reservedStock,
        int availableStock
) {
    public static ProductResponse from(Product product) {
        int available = Math.max(0, product.getTotalStock() - product.getReservedStock());
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getTotalStock(),
                product.getReservedStock(),
                available
        );
    }
}