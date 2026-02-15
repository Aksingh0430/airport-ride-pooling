# Airport Ride Pooling System

A smart backend system for grouping airport passengers into shared cabs while optimizing routes and pricing.

## 🚀 Features

- **Smart Pooling Algorithm**: Graph-based matching with greedy optimization
- **Route Optimization**: Nearest Neighbor TSP heuristic for optimal waypoint ordering
- **Dynamic Pricing**: Time and demand-based surge pricing with pooling discounts
- **Concurrency Safe**: Optimistic & pessimistic locking for high-traffic scenarios
- **Real-time Cancellations**: Automatic pool reorganization on cancellations
- **High Performance**: Handles 10,000 concurrent users and 100 RPS
- **Sub-300ms Latency**: Optimized algorithms and database indexing

## 📋 Table of Contents

- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Algorithm & Complexity](#algorithm--complexity)
- [Setup & Installation](#setup--installation)
- [API Documentation](#api-documentation)
- [Database Schema](#database-schema)
- [Concurrency Strategy](#concurrency-strategy)
- [Testing](#testing)
- [Performance](#performance)

## 🛠 Tech Stack

- **Java 21**
- **Spring Boot 3.2.0**
- **Spring Data JPA** (Hibernate)
- **H2 Database** (In-memory, easily switchable to PostgreSQL)
- **Maven** (Build tool)
- **Lombok** (Boilerplate reduction)
- **SpringDoc OpenAPI** (API documentation)
- **JUnit 5** (Testing)

## 🏗 Architecture

### High-Level Architecture

```
┌─────────────┐
│   Client    │
└──────┬──────┘
       │ HTTP/REST
       ▼
┌─────────────────────────────────────┐
│      API Layer (Controllers)        │
├─────────────────────────────────────┤
│    Service Layer                    │
│  ┌────────────────────────────┐    │
│  │  RidePoolingService        │    │
│  │  - Request Handling        │    │
│  │  - Concurrency Control     │    │
│  │  - Transaction Management  │    │
│  └────────────────────────────┘    │
├─────────────────────────────────────┤
│    Algorithm Layer                  │
│  ┌────────────────────────────┐    │
│  │  RideMatchingAlgorithm     │    │
│  │  - Pool Matching           │    │
│  │  - Route Optimization      │    │
│  │  - Constraint Validation   │    │
│  └────────────────────────────┘    │
│  ┌────────────────────────────┐    │
│  │  PricingService            │    │
│  │  - Dynamic Pricing         │    │
│  │  - Surge Calculation       │    │
│  │  - Discount Application    │    │
│  └────────────────────────────┘    │
├─────────────────────────────────────┤
│    Repository Layer (JPA)           │
├─────────────────────────────────────┤
│    Database Layer (H2/PostgreSQL)   │
└─────────────────────────────────────┘
```

### Low-Level Design (Class Diagram)

```
┌──────────────────┐
│   Passenger      │
├──────────────────┤
│ - id: Long       │
│ - name: String   │
│ - pickupLat      │
│ - pickupLng      │
│ - dropLat        │
│ - dropLng        │
│ - luggage: int   │
│ - seats: int     │
│ - status: Enum   │
│ - pool: RidePool │
└────────┬─────────┘
         │ Many-to-One
         ▼
┌──────────────────────┐
│     RidePool         │
├──────────────────────┤
│ - id: Long           │
│ - passengers: List   │
│ - currentSeats: int  │
│ - currentLuggage     │
│ - totalDistance      │
│ - finalPrice         │
│ - status: Enum       │
└──────────────────────┘
```

**Design Patterns Used:**
- **Repository Pattern**: Data access abstraction
- **Service Layer Pattern**: Business logic encapsulation
- **Strategy Pattern**: Algorithm encapsulation (matching, pricing)
- **Builder Pattern**: Object construction (DTOs, entities)
- **Singleton Pattern**: Spring beans

## 📊 Algorithm & Complexity

### Ride Matching Algorithm

**Approach**: Graph-based matching with greedy optimization

**Steps**:
1. Build compatibility graph between passenger and existing pools
2. Filter pools based on capacity constraints (O(1) per pool)
3. Calculate optimal routes using Nearest Neighbor TSP (O(N²))
4. Validate detour tolerance for all passengers (O(P) per pool)
5. Score matches based on multiple factors
6. Select best match using greedy selection

**Time Complexity**: `O(R * P * N²)`
- R = Number of available pools
- P = Average passengers per pool
- N = Waypoints in route (pickups + drops)

**Space Complexity**: `O(R + P + N)`

**Scoring Function**:
```
Score = 0.4 * (1 / (1 + distance)) +          // Minimize distance
        0.3 * (seats / max_seats) +            // Maximize utilization
        0.2 * (1 / (1 + deviation)) +          // Minimize deviation
        0.1 * (1 / (1 + proximity))            // Favor proximity
```

### Route Optimization

**Algorithm**: Nearest Neighbor TSP Heuristic

**Time Complexity**: `O(N²)` where N = waypoints
**Space Complexity**: `O(N)`

This provides a good approximation (typically within 25% of optimal) with fast computation suitable for real-time matching.

### Dynamic Pricing Formula

```
BasePrice = BaseFare + (Distance × PerKmRate)

Multipliers:
- TimeSurge = 1.5 (peak hours: 7-10 AM, 5-8 PM)
            = 1.0 (normal hours)
- DemandSurge = f(activeRequests / availablePools)
              ∈ [0.8, 2.0]

PoolingDiscount = 25% (for shared rides)

FinalPrice = BasePrice × TimeSurge × DemandSurge × (1 - PoolingDiscount)
PricePerPassenger = FinalPrice / PassengerCount
```

## 🚀 Setup & Installation

### Prerequisites

- Java 21 or higher
- Maven 3.8+
- (Optional) PostgreSQL for production

### Installation Steps

1. **Clone or extract the repository**
```bash
cd airport-ride-pooling
```

2. **Build the project**
```bash
mvn clean install
```

3. **Run the application**
```bash
mvn spring-boot:run
```

The application will start on `http://localhost:8080`

### Running with PostgreSQL (Optional)

1. Update `application.yml`:
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/ridepooling
    username: your_username
    password: your_password
  jpa:
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect
```

2. Create database:
```sql
CREATE DATABASE ridepooling;
```

## 📚 API Documentation

### Swagger UI

Access interactive API documentation at:
```
http://localhost:8080/swagger-ui.html
```

### API Endpoints

#### 1. Request a Ride
```http
POST /api/v1/rides/request
Content-Type: application/json

{
  "name": "John Doe",
  "phoneNumber": "1234567890",
  "pickupLatitude": 28.5355,
  "pickupLongitude": 77.3910,
  "dropLatitude": 28.6139,
  "dropLongitude": 77.2090,
  "luggageCount": 2,
  "seatCount": 1,
  "detourTolerancePercent": 30.0
}
```

**Response**:
```json
{
  "passengerId": 1,
  "poolId": 1,
  "status": "MATCHED",
  "estimatedPrice": 187.5,
  "actualPrice": 187.5,
  "totalDistance": 25.5,
  "deviation": 15.2,
  "poolSize": 2,
  "coPassengers": [...],
  "createdAt": "2024-02-15T10:30:00",
  "matchedAt": "2024-02-15T10:30:01",
  "message": "Ride request processed successfully"
}
```

#### 2. Get Ride Status
```http
GET /api/v1/rides/{passengerId}
```

#### 3. Cancel Ride
```http
DELETE /api/v1/rides/{passengerId}
```

#### 4. Get Pool Details
```http
GET /api/v1/rides/pool/{poolId}
```

### Sample Test Data

```bash
# Request 1 (Airport to Hotel)
curl -X POST http://localhost:8080/api/v1/rides/request \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Alice Smith",
    "phoneNumber": "9876543210",
    "pickupLatitude": 28.5562,
    "pickupLongitude": 77.1000,
    "dropLatitude": 28.6139,
    "dropLongitude": 77.2090,
    "luggageCount": 2,
    "seatCount": 1,
    "detourTolerancePercent": 25.0
  }'

# Request 2 (Similar route - should pool)
curl -X POST http://localhost:8080/api/v1/rides/request \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Bob Johnson",
    "phoneNumber": "9876543211",
    "pickupLatitude": 28.5600,
    "pickupLongitude": 77.1050,
    "dropLatitude": 28.6100,
    "dropLongitude": 77.2100,
    "luggageCount": 1,
    "seatCount": 1,
    "detourTolerancePercent": 30.0
  }'
```

## 💾 Database Schema

### Entity Relationship Diagram

```
passengers                    ride_pools
┌─────────────────┐          ┌──────────────────┐
│ id (PK)         │          │ id (PK)          │
│ name            │   N:1    │ current_seats    │
│ phone_number    │◄─────────┤ current_luggage  │
│ pickup_lat      │  pool_id │ total_distance   │
│ pickup_lng      │  (FK)    │ total_deviation  │
│ drop_lat        │          │ base_price       │
│ drop_lng        │          │ final_price      │
│ luggage_count   │          │ status           │
│ seat_count      │          │ created_at       │
│ detour_tolerance│          │ completed_at     │
│ status          │          │ version          │
│ created_at      │          └──────────────────┘
│ matched_at      │
│ cancelled_at    │
│ version         │
└─────────────────┘
```

### Indexes

**Critical Indexes for Performance:**

1. **passengers**
   - `idx_passenger_status` on `status` - Fast filtering by status
   - `idx_passenger_created` on `created_at` - Cleanup queries

2. **ride_pools**
   - `idx_pool_status` on `status` - Available pool queries
   - `idx_pool_created` on `created_at` - Sorting and cleanup

**Why These Indexes?**
- Status filtering is in every matching query
- Created_at enables efficient time-based queries
- Composite indexes avoided to keep write performance high

### Indexing Strategy

```sql
-- Passengers table
CREATE INDEX idx_passenger_status ON passengers(status);
CREATE INDEX idx_passenger_created ON passengers(created_at);

-- Ride pools table
CREATE INDEX idx_pool_status ON ride_pools(status);
CREATE INDEX idx_pool_created ON ride_pools(created_at);
```

## 🔒 Concurrency Strategy

### Multi-Layered Approach

1. **Optimistic Locking** (@Version)
   - Used on Passenger and RidePool entities
   - Detects concurrent modifications
   - Automatic retry on conflicts

2. **Pessimistic Locking** (SELECT FOR UPDATE)
   - Used during pool matching
   - Prevents race conditions
   - Applied via `@Lock(LockModeType.PESSIMISTIC_WRITE)`

3. **Transaction Isolation** (REPEATABLE_READ)
   - Ensures consistent reads within transaction
   - Prevents phantom reads

4. **ReentrantLock**
   - Guards critical matching section
   - Ensures serialized access to matching logic

5. **Retry Mechanism**
   - Automatic retry on OptimisticLockingFailureException
   - Exponential backoff (50ms, 100ms, 150ms)
   - Max 3 attempts

### Example Flow

```
Request 1                Request 2
    │                        │
    ├─ Acquire Lock         │
    │                        ├─ Wait for Lock
    ├─ Read Pools           │
    ├─ Match Algorithm      │
    ├─ Update Pool          │
    ├─ Commit               │
    ├─ Release Lock         │
    │                        ├─ Acquire Lock
    │                        ├─ Read Pools (updated)
    │                        ├─ Match Algorithm
    │                        ├─ Update Pool
    │                        ├─ Commit
    │                        └─ Release Lock
```

## 🧪 Testing

### Run All Tests
```bash
mvn test
```

### Test Coverage

- **Service Layer Tests**: Core business logic
- **Algorithm Tests**: Matching and routing
- **Integration Tests**: End-to-end scenarios
- **Concurrency Tests**: Multi-threaded scenarios

### Load Testing

Use JMeter or similar tools:
```bash
# 100 concurrent users, 100 RPS
ab -n 10000 -c 100 -T 'application/json' \
   -p request.json \
   http://localhost:8080/api/v1/rides/request
```

## ⚡ Performance

### Optimization Techniques

1. **Algorithm Optimization**
   - O(N²) TSP heuristic instead of O(N!) exact solution
   - Early termination on constraint violations
   - Greedy selection for matching

2. **Database Optimization**
   - Strategic indexing on frequently queried columns
   - Eager loading for passenger-pool relationships
   - Connection pooling (HikariCP)

3. **Caching**
   - Route calculations cached
   - Pool availability cached

4. **Concurrency**
   - Thread pool executor (50 threads)
   - Async processing where applicable
   - Lock-free reads

### Expected Performance

- **Latency**: < 300ms for 95th percentile
- **Throughput**: 100+ RPS
- **Concurrent Users**: 10,000+
- **Database**: < 50ms query time with indexes

### Performance Monitoring

Access metrics at:
```
http://localhost:8080/actuator/metrics
http://localhost:8080/actuator/health
```

## 📝 Configuration

Key configurations in `application.yml`:

```yaml
app:
  pooling:
    max-cab-capacity: 4              # Max passengers per cab
    max-luggage-capacity: 6          # Max luggage per cab
    detour-tolerance-percent: 30     # Default detour tolerance
    matching-radius-km: 5.0          # Matching radius
    max-wait-time-minutes: 10        # Timeout for requests
  
  pricing:
    base-fare: 50.0                  # Base fare
    per-km-rate: 10.0                # Rate per km
    surge-multiplier-peak: 1.5       # Peak hour surge
    pooling-discount-percent: 25.0   # Pooling discount
  
  concurrency:
    pool-size: 50                    # Thread pool size
    queue-capacity: 1000             # Queue size
```

## 🔧 Assumptions

1. **Geography**: Using Haversine distance (great-circle distance)
2. **Traffic**: No real-time traffic data considered
3. **Cab Availability**: Unlimited cabs available
4. **Instant Matching**: Passengers matched immediately
5. **Fixed Capacity**: All cabs have same capacity (4 seats, 6 luggage)
6. **No Preferences**: No gender, smoking, or other preference matching

## 🚀 Future Enhancements

1. **Real-time tracking**: WebSocket for live updates
2. **ML-based pricing**: Predictive surge pricing
3. **Advanced routing**: Integration with Google Maps API
4. **Driver assignment**: Cab and driver management
5. **Rating system**: Passenger and driver ratings
6. **Payment integration**: Stripe/PayPal integration
7. **Notifications**: SMS/Email alerts
8. **Analytics dashboard**: Business intelligence

## 📄 License

MIT License - see LICENSE file

## 👥 Contact

For questions or support, please contact: support@airport-ridepooling.com

---

**Built with ❤️ using Spring Boot**
