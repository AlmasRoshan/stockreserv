# stockreserv API Documentation

Base URL (EC2): `[http://3.25.236.231:8080](http://3.25.236.231:8080)`

This API uses `GET` and `POST` across `/api/products` and `/api/reservations` (no `PUT` or `DELETE`, and no Swagger/OpenAPI configured).

---

## 1. Health Check

### Check Application Health
- **Method & Path:** `GET /actuator/health`
- **What it does:** Checks whether the Spring Boot application is running and healthy.
- **Request Body:** None
- **Response (`200 OK`):**

```json
{
  "status": "UP",
  "groups": ["liveness", "readiness"]
}
```

---

## 2. Products (`/api/products`)

### Create a Product
- **Method & Path:** `POST /api/products`
- **What it does:** Creates a product with `sku`, `name`, and initial `totalStock`.
- **Request Body (`CreateProductRequest`):**

```json
{
  "sku": "SKU-LAPTOP-1",
  "name": "Developer Laptop",
  "totalStock": 10
}
```

- **Response (`201 Created` - `ProductResponse`):**

```json
{
  "id": 1,
  "sku": "SKU-LAPTOP-1",
  "name": "Developer Laptop",
  "totalStock": 10,
  "reservedStock": 0,
  "availableStock": 10
}
```

### Get Product by ID
- **Method & Path:** `GET /api/products/{id}`
- **What it does:** Returns a single product's details and current `totalStock`, `reservedStock` (held stock), and `availableStock`.
- **Request Body:** None
- **Response (`200 OK` - `ProductResponse`):**

```json
{
  "id": 1,
  "sku": "SKU-LAPTOP-1",
  "name": "Developer Laptop",
  "totalStock": 10,
  "reservedStock": 3,
  "availableStock": 7
}
```

### Get Stock Movement History
- **Method & Path:** `GET /api/products/{id}/movements`
- **What it does:** Shows the history of stock changes for a product (`INITIAL_STOCK`, `RESERVE`, `ORDER_CONFIRM`, `RESERVATION_CANCEL`, `RESERVATION_EXPIRED`).
- **Request Body:** None
- **Response (`200 OK` - `StockMovementResponse[]`):**

```json
[
  {
    "id": 1,
    "productId": 1,
    "delta": 10,
    "movementType": "INITIAL_STOCK",
    "referenceId": "PRD-1",
    "createdAt": "2026-12-10T10:00:00Z"
  }
]
```

### Expire Overdue Reservations
- **Method & Path:** `POST /api/products/reservations/expire`
- **What it does:** Expires overdue active holds, releases their reserved stock, and records `RESERVATION_EXPIRED` movements.
- **Request Body:** None
- **Response (`200 OK` - `ExpireResponse`):**

```json
{
  "expiredCount": 1
}
```

---

## 3. Reservations (`/api/reservations`)

### Reserve (Hold) Stock
- **Method & Path:** `POST /api/reservations`
- **What it does:** Temporarily holds `quantity` units of `productId` for `ttlMinutes` (defaults to `15` minutes if omitted).
- **Request Body (`ReserveStockRequest`):**

```json
{
  "productId": 1,
  "quantity": 3,
  "ttlMinutes": 15
}
```

- **Response (`201 Created` - `ReservationResponse`):**

```json
{
  "id": 1,
  "productId": 1,
  "quantity": 3,
  "status": "ACTIVE",
  "expiresAt": "2026-12-10T10:15:00Z",
  "createdAt": "2026-12-10T10:00:00Z"
}
```

### Confirm Reservation into an Order
- **Method & Path:** `POST /api/reservations/{id}/confirm`
- **What it does:** Converts an active reservation into a confirmed order using `customerReference` and deducts stock.
- **Request Body (`ConfirmOrderRequest`):**

```json
{
  "customerReference": "ORD-REF-100"
}
```

- **Response (`200 OK` - `OrderResponse`):**

```json
{
  "id": 1,
  "reservationId": 1,
  "customerReference": "ORD-REF-100",
  "status": "CREATED",
  "createdAt": "2026-12-10T10:05:00Z"
}
```

### Cancel Reservation
- **Method & Path:** `POST /api/reservations/{id}/cancel`
- **What it does:** Cancels an active reservation and releases its held stock back to `availableStock`.
- **Request Body:** None
- **Response (`200 OK` - `ReservationResponse`):**

```json
{
  "id": 1,
  "productId": 1,
  "quantity": 3,
  "status": "CANCELLED",
  "expiresAt": "2026-12-10T10:15:00Z",
  "createdAt": "2026-12-10T10:00:00Z"
}
```

---

## 4. Common Status Codes
- `200 OK` / `201 Created`: Request succeeded.
- `400 Bad Request`: Invalid or missing fields.
- `404 Not Found`: Product or reservation ID not found.
- `409 Conflict`: Duplicate SKU, insufficient stock, or invalid reservation state.
