# Resource Reservation API

A robust REST API for managing reservations of shared resources (rooms, equipment, vehicles) within an organization.

Built with **Java 17** and **Spring Boot 3.2.1**.

## 🚀 Quick Start

### Prerequisites
- Java 17+
- Maven 3.8+
- Docker & Docker Compose

### Run the Application

```bash
# 1. Start PostgreSQL
docker-compose up -d

# 2. Build and run
mvn spring-boot:run

# 3. Access Swagger UI
# http://localhost:8080/swagger-ui.html
```

### Run Tests
```bash
mvn test
```

---

## 📋 Business Rules

| Rule | Value | Rationale |
|------|-------|-----------|
| **No overlapping reservations** | - | Core requirement - prevents double booking |
| **Max active reservations** | 5 per user | Prevents resource monopolization |
| **Advance booking limit** | 30 days | Ensures fair access for all users |
| **Minimum duration** | 30 minutes | Avoids impractical micro-bookings |
| **Maximum duration** | 8 hours | Allows resource sharing throughout the day |
| **Cancellation buffer** | 1 hour | Gives others time to book released slots |

### Reservation Status Flow

```
PENDING → CONFIRMED → COMPLETED
    ↓         ↓
   CANCELLED ←
```

---

## 🔐 Concurrency Handling

The system uses a **dual locking strategy** to prevent race conditions:

### 1. Pessimistic Locking (SELECT FOR UPDATE)
- Applied when **creating reservations**
- Locks all overlapping reservations during conflict check
- Prevents TOCTOU (Time-of-Check to Time-of-Use) race conditions

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT r FROM Reservation r WHERE ...")
List<Reservation> findOverlappingReservationsWithLock(...);
```

### 2. Optimistic Locking (@Version)
- Applied to all **reservation updates**
- Detects concurrent modifications at commit time
- Returns `409 Conflict` if version mismatch

**Why both?**
- Pessimistic lock protects the **creation** path (most critical)
- Optimistic lock protects **updates** without performance overhead

---

## 🏗️ Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                      REST Controllers                        │
│  UserController | ResourceController | ReservationController │
├─────────────────────────────────────────────────────────────┤
│                        Service Layer                         │
│    UserService   |  ResourceService  |  ReservationService   │
├─────────────────────────────────────────────────────────────┤
│                      Repository Layer                        │
│  UserRepository  | ResourceRepository | ReservationRepository│
├─────────────────────────────────────────────────────────────┤
│                    PostgreSQL Database                       │
└─────────────────────────────────────────────────────────────┘
```

### Project Structure
```
src/main/java/net/hamza/systemreservation/
├── config/             # Configuration classes
├── controller/         # REST endpoints
├── dto/                # Request/Response DTOs
├── exception/          # Custom exceptions & handler
├── model/              # JPA entities
├── repository/         # Data access layer
└── service/            # Business logic
```

---

## 📡 API Endpoints

### Users
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/users` | Create user |
| GET | `/api/users` | List all users |
| GET | `/api/users/{id}` | Get user by ID |
| PUT | `/api/users/{id}` | Update user |
| DELETE | `/api/users/{id}` | Delete user |

### Resources
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/resources` | Create resource |
| GET | `/api/resources?type=ROOM` | List resources (filter by type) |
| GET | `/api/resources/{id}` | Get resource by ID |
| PUT | `/api/resources/{id}` | Update resource |
| DELETE | `/api/resources/{id}` | Soft delete (deactivate) |

### Reservations
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/reservations` | Create reservation |
| GET | `/api/reservations?userId=1` | List with filters |
| GET | `/api/reservations/{id}` | Get by ID |
| PUT | `/api/reservations/{id}/confirm` | Confirm reservation |
| PUT | `/api/reservations/{id}/cancel` | Cancel reservation |
| GET | `/api/reservations/resource/{id}/availability?start=...&end=...` | Check availability |
| GET | `/api/reservations/resource/{id}/calendar?from=...&to=...` | Calendar view |

---

## 🧪 Testing

### Test Coverage

| Test Type | File | Coverage |
|-----------|------|----------|
| Unit | `ReservationServiceTest` | Business rules, validation, status transitions |
| Controller | `ReservationControllerTest` | HTTP responses, error handling |
| Concurrency | `ConcurrencyIT` | 10 concurrent users booking same slot |

### Concurrency Test
The `ConcurrencyIT` test simulates 10 users attempting to book the same slot simultaneously:
- **Expected**: 1 success, 9 conflicts
- **Validates**: Pessimistic locking prevents double booking

---

## 🔧 Technical Choices

| Choice | Alternative | Rationale |
|--------|-------------|-----------|
| **PostgreSQL** | H2, MySQL | Production-ready, excellent locking support, JSON support |
| **Pessimistic Lock** | Optimistic only | Guarantees no conflicts for simultaneous booking |
| **Soft Delete** | Hard delete | Preserves audit trail, prevents FK violations |
| **Spring Boot 3.2** | 2.x | Jakarta EE, virtual threads ready |
| **Lombok** | Manual code | Reduces boilerplate, improves readability |

---

## ⚠️ Known Limitations

1. **No Authentication** - User ID passed in request body. In production, use JWT/OAuth.
2. **Single Node** - For horizontal scaling, use distributed locking (Redis/Zookeeper).
3. **No Email Notifications** - Confirmation/reminder emails not implemented.
4. **No Recurring Reservations** - Each booking is one-time only.
5. **No Time Zone Handling** - All times assumed to be server-local.

---

## 📊 Database Schema

```sql
users (id, name, email, created_at, updated_at)
resources (id, name, description, type, capacity, active, created_at, updated_at)
reservations (id, user_id, resource_id, start_time, end_time, status, notes, created_at, updated_at, version)
```

### Indexes
- `idx_reservation_resource_time` - Optimizes overlap queries
- `idx_reservation_user` - User reservation lookups
- `idx_reservation_status` - Status filtering

---

## 📝 Configuration

All business rules are configurable in `application.properties`:

```properties
reservation.max-active-per-user=5
reservation.max-advance-days=30
reservation.min-duration-minutes=30
reservation.max-duration-hours=8
reservation.cancellation-buffer-hours=1
```

---

## 📄 License

MIT
