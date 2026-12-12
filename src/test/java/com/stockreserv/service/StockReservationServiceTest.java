package com.stockreserv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.stockreserv.entity.Order;
import com.stockreserv.entity.Product;
import com.stockreserv.entity.Reservation;
import com.stockreserv.entity.ReservationStatus;
import com.stockreserv.entity.StockMovement;
import com.stockreserv.repository.ProductRepository;
import com.stockreserv.repository.ReservationRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class StockReservationServiceTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private StockReservationService stockReservationService;

    @Test
    void createsProductAndRecordsInitialMovement() {
        Product created = stockReservationService.createProduct("SKU-201", "USB-C Hub", 15);

        assertNotNull(created.getId());
        assertEquals("SKU-201", created.getSku());
        assertEquals(15, created.getTotalStock());
        assertEquals(0, created.getReservedStock());

        Product fetched = stockReservationService.getProduct(created.getId());
        assertEquals("USB-C Hub", fetched.getName());

        List<StockMovement> movements = stockReservationService.getMovements(created.getId());
        assertEquals(1, movements.size());
        assertEquals("INITIAL_STOCK", movements.get(0).getMovementType());
        assertEquals(15, movements.get(0).getDelta());
    }

    @Test
    void createsProductWithZeroStockWithoutInitialMovement() {
        Product created = stockReservationService.createProduct("SKU-205", "HDMI Cable", 0);

        assertNotNull(created.getId());
        assertEquals(0, created.getTotalStock());
        assertEquals(0, created.getReservedStock());

        List<StockMovement> movements = stockReservationService.getMovements(created.getId());
        assertTrue(movements.isEmpty());
    }

    @Test
    void rejectsDuplicateSkuAndMissingProduct() {
        stockReservationService.createProduct("SKU-202", "Webcam", 5);

        assertThrows(
                IllegalStateException.class,
                () -> stockReservationService.createProduct("SKU-202", "Duplicate Webcam", 5)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> stockReservationService.getProduct(999999L)
        );
    }

    @Test
    void reservesAndConfirmsOrderSuccessfully() {
        Product product = productRepository.save(new Product("SKU-101", "Wireless Mouse", 10, 0));

        Reservation reservation = stockReservationService.reserveStock(product.getId(), 4, 15);
        assertEquals(ReservationStatus.ACTIVE, reservation.getStatus());

        Product afterReserve = productRepository.findById(product.getId()).orElseThrow();
        assertEquals(10, afterReserve.getTotalStock());
        assertEquals(4, afterReserve.getReservedStock());

        Order order = stockReservationService.confirmOrder(reservation.getId(), "CUST-001");
        assertNotNull(order.getId());

        Product afterConfirm = productRepository.findById(product.getId()).orElseThrow();
        assertEquals(6, afterConfirm.getTotalStock());
        assertEquals(0, afterConfirm.getReservedStock());
    }

    @Test
    void reservesStockWithDefaultTtlWhenTtlIsNonPositive() {
        Product product = stockReservationService.createProduct("SKU-206", "Mouse Pad", 10);
        Instant beforeCall = Instant.now();

        Reservation reservation = stockReservationService.reserveStock(product.getId(), 2, 0);

        assertEquals(ReservationStatus.ACTIVE, reservation.getStatus());
        assertTrue(reservation.getExpiresAt().isAfter(beforeCall.plus(14, ChronoUnit.MINUTES)));
    }

    @Test
    void rejectsConfirmingMissingOrInactiveOrExpiredReservation() {
        assertThrows(
                IllegalArgumentException.class,
                () -> stockReservationService.confirmOrder(999999L, "CUST-999")
        );

        Product product = stockReservationService.createProduct("SKU-207", "Docking Station", 10);
        Reservation reservation = stockReservationService.reserveStock(product.getId(), 2, 15);
        stockReservationService.confirmOrder(reservation.getId(), "CUST-002");

        assertThrows(
                IllegalStateException.class,
                () -> stockReservationService.confirmOrder(reservation.getId(), "CUST-002")
        );

        Reservation expiredCandidate = stockReservationService.reserveStock(product.getId(), 2, 15);
        expiredCandidate.setExpiresAt(Instant.now().minus(5, ChronoUnit.MINUTES));
        reservationRepository.save(expiredCandidate);

        assertThrows(
                IllegalStateException.class,
                () -> stockReservationService.confirmOrder(expiredCandidate.getId(), "CUST-003")
        );
    }

    @Test
    void cancelsActiveReservationAndReleasesStock() {
        Product product = stockReservationService.createProduct("SKU-203", "Monitor Stand", 8);
        Reservation reservation = stockReservationService.reserveStock(product.getId(), 3, 15);

        Reservation cancelled = stockReservationService.cancelReservation(reservation.getId());
        assertEquals(ReservationStatus.CANCELLED, cancelled.getStatus());

        Product updated = productRepository.findById(product.getId()).orElseThrow();
        assertEquals(8, updated.getTotalStock());
        assertEquals(0, updated.getReservedStock());
        assertEquals(8, updated.getTotalStock() - updated.getReservedStock());

        assertThrows(
                IllegalStateException.class,
                () -> stockReservationService.cancelReservation(reservation.getId())
        );
    }

    @Test
    void expiresOverdueReservationsAndReleasesStock() {
        Product product = stockReservationService.createProduct("SKU-204", "Desk Lamp", 12);
        Reservation overdue = stockReservationService.reserveStock(product.getId(), 5, 15);
        Reservation future = stockReservationService.reserveStock(product.getId(), 2, 30);

        Instant past = Instant.now().minus(10, ChronoUnit.MINUTES);
        overdue.setExpiresAt(past);
        reservationRepository.save(overdue);

        int expiredCount = stockReservationService.expireOverdueReservations();
        assertEquals(1, expiredCount);

        Reservation afterExpire = reservationRepository.findById(overdue.getId()).orElseThrow();
        assertEquals(ReservationStatus.EXPIRED, afterExpire.getStatus());

        Reservation stillActive = reservationRepository.findById(future.getId()).orElseThrow();
        assertEquals(ReservationStatus.ACTIVE, stillActive.getStatus());

        Product updated = productRepository.findById(product.getId()).orElseThrow();
        assertEquals(12, updated.getTotalStock());
        assertEquals(2, updated.getReservedStock());
        assertEquals(10, updated.getTotalStock() - updated.getReservedStock());
    }

    @Test
    void rejectsReservationWhenStockInsufficientOrInvalidQuantity() {
        Product product = productRepository.save(new Product("SKU-102", "Mechanical Keyboard", 3, 0));

        assertThrows(
                IllegalArgumentException.class,
                () -> stockReservationService.reserveStock(product.getId(), 0, 15)
        );
        assertThrows(
                IllegalStateException.class,
                () -> stockReservationService.reserveStock(product.getId(), 5, 15)
        );
    }
}
