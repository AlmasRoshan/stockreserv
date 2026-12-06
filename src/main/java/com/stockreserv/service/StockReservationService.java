package com.stockreserv.service;

import com.stockreserv.entity.Order;
import com.stockreserv.entity.OrderStatus;
import com.stockreserv.entity.Product;
import com.stockreserv.entity.Reservation;
import com.stockreserv.entity.ReservationStatus;
import com.stockreserv.entity.StockMovement;
import com.stockreserv.repository.OrderRepository;
import com.stockreserv.repository.ProductRepository;
import com.stockreserv.repository.ReservationRepository;
import com.stockreserv.repository.StockMovementRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StockReservationService {

    private final ProductRepository productRepository;
    private final ReservationRepository reservationRepository;
    private final OrderRepository orderRepository;
    private final StockMovementRepository stockMovementRepository;

    public StockReservationService(
            ProductRepository productRepository,
            ReservationRepository reservationRepository,
            OrderRepository orderRepository,
            StockMovementRepository stockMovementRepository) {
        this.productRepository = productRepository;
        this.reservationRepository = reservationRepository;
        this.orderRepository = orderRepository;
        this.stockMovementRepository = stockMovementRepository;
    }

    @Transactional
    public Product createProduct(String sku, String name, int totalStock) {
        if (productRepository.findBySku(sku).isPresent()) {
            throw new IllegalStateException("Product with SKU already exists: " + sku);
        }
        Instant now = Instant.now();
        Product saved = productRepository.save(new Product(sku, name, totalStock, 0));
        if (totalStock > 0) {
            stockMovementRepository.save(new StockMovement(
                    saved,
                    totalStock,
                    "INITIAL_STOCK",
                    "PRD-" + saved.getId(),
                    now
            ));
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public Product getProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
    }

    @Transactional(readOnly = true)
    public List<StockMovement> getMovements(Long productId) {
        getProduct(productId);
        return stockMovementRepository.findByProductIdOrderByCreatedAtDesc(productId);
    }

    @Transactional
    public Reservation reserveStock(Long productId, int quantity, long ttlMinutes) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Reservation quantity must be greater than zero");
        }
        long effectiveTtl = ttlMinutes > 0 ? ttlMinutes : 15;

        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        int available = product.getTotalStock() - product.getReservedStock();
        if (available < quantity) {
            throw new IllegalStateException("Insufficient available stock. Requested: " + quantity + ", Available: " + available);
        }

        product.setReservedStock(product.getReservedStock() + quantity);
        productRepository.save(product);

        Instant now = Instant.now();
        Reservation reservation = new Reservation(
                product,
                quantity,
                ReservationStatus.ACTIVE,
                now.plus(effectiveTtl, ChronoUnit.MINUTES),
                now
        );
        Reservation saved = reservationRepository.save(reservation);

        stockMovementRepository.save(new StockMovement(
                product,
                -quantity,
                "RESERVE",
                "RES-" + saved.getId(),
                now
        ));

        return saved;
    }

    @Transactional
    public Order confirmOrder(Long reservationId, String customerReference) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found: " + reservationId));

        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new IllegalStateException("Only ACTIVE reservations can be confirmed. Current status: " + reservation.getStatus());
        }

        Instant now = Instant.now();
        if (reservation.getExpiresAt().isBefore(now)) {
            reservation.setStatus(ReservationStatus.EXPIRED);
            reservationRepository.save(reservation);
            throw new IllegalStateException("Reservation has already expired");
        }

        Product product = productRepository.findByIdForUpdate(reservation.getProduct().getId())
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        int qty = reservation.getQuantity();
        product.setReservedStock(Math.max(0, product.getReservedStock() - qty));
        product.setTotalStock(Math.max(0, product.getTotalStock() - qty));
        productRepository.save(product);

        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservationRepository.save(reservation);

        Order order = orderRepository.save(new Order(
                reservation.getId(),
                customerReference,
                OrderStatus.CREATED,
                now
        ));

        stockMovementRepository.save(new StockMovement(
                product,
                -qty,
                "ORDER_CONFIRM",
                "ORD-" + order.getId(),
                now
        ));

        return order;
    }

    @Transactional
    public Reservation cancelReservation(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found: " + reservationId));

        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new IllegalStateException("Only ACTIVE reservations can be cancelled. Current status: " + reservation.getStatus());
        }

        Product product = productRepository.findByIdForUpdate(reservation.getProduct().getId())
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        int qty = reservation.getQuantity();
        product.setReservedStock(Math.max(0, product.getReservedStock() - qty));
        productRepository.save(product);

        Instant now = Instant.now();
        reservation.setStatus(ReservationStatus.CANCELLED);
        Reservation saved = reservationRepository.save(reservation);

        stockMovementRepository.save(new StockMovement(
                product,
                qty,
                "RESERVATION_CANCEL",
                "RES-" + saved.getId(),
                now
        ));

        return saved;
    }

    @Transactional
    public int expireOverdueReservations() {
        Instant now = Instant.now();
        int expiredCount = 0;

        for (Reservation reservation : reservationRepository.findByStatus(ReservationStatus.ACTIVE)) {
            if (!reservation.getExpiresAt().isAfter(now)) {
                Product product = productRepository.findByIdForUpdate(reservation.getProduct().getId())
                        .orElseThrow(() -> new IllegalArgumentException("Product not found"));

                int qty = reservation.getQuantity();
                product.setReservedStock(Math.max(0, product.getReservedStock() - qty));
                productRepository.save(product);

                reservation.setStatus(ReservationStatus.EXPIRED);
                reservationRepository.save(reservation);

                stockMovementRepository.save(new StockMovement(
                        product,
                        qty,
                        "RESERVATION_EXPIRED",
                        "RES-" + reservation.getId(),
                        now
                ));
                expiredCount++;
            }
        }
        return expiredCount;
    }
}