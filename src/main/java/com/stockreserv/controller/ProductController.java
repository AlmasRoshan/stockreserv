package com.stockreserv.controller;

import com.stockreserv.dto.CreateProductRequest;
import com.stockreserv.dto.ProductResponse;
import com.stockreserv.dto.StockMovementResponse;
import com.stockreserv.repository.ProductRepository;
import com.stockreserv.service.StockReservationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final StockReservationService stockReservationService;
    private final ProductRepository productRepository;

    public ProductController(StockReservationService stockReservationService, ProductRepository productRepository) {
        this.stockReservationService = stockReservationService;
        this.productRepository = productRepository;
    }

    public record ExpireResponse(int expiredCount) {}

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getAll() {
        List<ProductResponse> list = productRepository.findAll().stream()
                .map(ProductResponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        var created = stockReservationService.createProduct(
                request.sku(),
                request.name(),
                request.totalStock()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ProductResponse.from(created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getById(@PathVariable Long id) {
        var product = stockReservationService.getProduct(id);
        return ResponseEntity.ok(ProductResponse.from(product));
    }

    @GetMapping("/{id}/movements")
    public ResponseEntity<List<StockMovementResponse>> movements(@PathVariable Long id) {
        List<StockMovementResponse> list = stockReservationService.getMovements(id).stream()
                .map(StockMovementResponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/reservations/expire")
    public ResponseEntity<ExpireResponse> expireNow() {
        int expired = stockReservationService.expireOverdueReservations();
        return ResponseEntity.ok(new ExpireResponse(expired));
    }
}