package com.stockreserv.repository;

import com.stockreserv.entity.Reservation;
import com.stockreserv.entity.ReservationStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByStatus(ReservationStatus status);

    List<Reservation> findByProductId(Long productId);
}