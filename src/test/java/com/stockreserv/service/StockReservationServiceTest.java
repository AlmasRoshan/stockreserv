package com.stockreserv.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.stockreserv.entity.Order;
import com.stockreserv.entity.Product;
import com.stockreserv.entity.Reservation;
import com.stockreserv.entity.ReservationStatus;
import com.stockreserv.repository.ProductRepository;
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
    private StockReservationService stockReservationService;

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
    void rejectsReservationWhenStockInsufficient() {
        Product product = productRepository.save(new Product("SKU-102", "Mechanical Keyboard", 3, 0));

        assertThrows(
                IllegalStateException.class,
                () -> stockReservationService.reserveStock(product.getId(), 5, 15)
        );
    }
}