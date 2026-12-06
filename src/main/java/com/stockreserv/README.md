# StockReserv

Inventory reservation and order confirmation backend built with **Java 21**, **Spring Boot**, **Spring Data JPA**, and **PostgreSQL** (with **H2** for test runs).

## Key Features
- **Stock & Reservation Lifecycle:** Reserve stock with TTL, confirm orders, cancel reservations, and expire overdue holds.
- **Concurrency & Data Integrity:** Pessimistic locking (`findByIdForUpdate`), `@Version` optimistic locking, transactional boundaries, and indexed JPA entities (`Product`, `Reservation`, `Order`, `StockMovement`).
- **REST API & Error Handling:** Clean DTOs, validation (`400`), not-found (`404`), and conflict (`409`) responses via `@RestControllerAdvice`.

## Running Tests Locally