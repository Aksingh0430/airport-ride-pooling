# Complete Setup & Run Guide

## Prerequisites

Before you begin, ensure you have the following installed:

### Required Software

1. **Java Development Kit (JDK) 17 or higher**
   ```bash
   # Check Java version
   java -version
   
   # Should output: java version "17.x.x" or higher
   ```
   
   **Download**: https://adoptium.net/ or https://www.oracle.com/java/technologies/downloads/

2. **Apache Maven 3.8+**
   ```bash
   # Check Maven version
   mvn -version
   
   # Should output: Apache Maven 3.8.x or higher
   ```
   
   **Download**: https://maven.apache.org/download.cgi

3. **Git** (for cloning repository)
   ```bash
   # Check Git version
   git --version
   ```

### Optional Software

4. **PostgreSQL** (for production use)
   - Default: H2 in-memory database (no installation needed)
   - For production: PostgreSQL 14+
   
5. **Redis** (for distributed caching - future enhancement)

6. **Postman** or **cURL** (for API testing)

## Quick Start (5 Minutes)

### Option 1: Using Maven (Recommended)

```bash
# Navigate to project directory
cd airport-ride-pooling

# Build and run
mvn spring-boot:run
```

### Option 2: Using JAR

```bash
# Build JAR
mvn clean package

# Run JAR
java -jar target/ride-pooling-1.0.0.jar
```

### Verify Installation

Once started, you should see:
```
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/
 :: Spring Boot ::                (v3.2.0)

...
Started AirportRidePoolingApplication in X.XXX seconds
```

## Accessing the Application

### 1. API Base URL
```
http://localhost:8080
```

### 2. Swagger UI (API Documentation)
```
http://localhost:8080/swagger-ui.html
```

### 3. H2 Database Console
```
URL: http://localhost:8080/h2-console
JDBC URL: jdbc:h2:mem:ridepooling
Username: sa
Password: (leave empty)
```

### 4. Health Check
```bash
curl http://localhost:8080/actuator/health
```

Expected response:
```json
{
  "status": "UP"
}
```

## Testing the API

### Method 1: Using Swagger UI

1. Open http://localhost:8080/swagger-ui.html
2. Navigate to "Ride Pooling" section
3. Click on "POST /api/v1/rides/request"
4. Click "Try it out"
5. Modify the request body
6. Click "Execute"

### Method 2: Using cURL

```bash
# Request a ride
curl -X POST http://localhost:8080/api/v1/rides/request \
  -H "Content-Type: application/json" \
  -d '{
    "name": "John Doe",
    "phoneNumber": "1234567890",
    "pickupLatitude": 28.5562,
    "pickupLongitude": 77.1000,
    "dropLatitude": 28.6139,
    "dropLongitude": 77.2090,
    "luggageCount": 2,
    "seatCount": 1,
    "detourTolerancePercent": 30.0
  }'
```

Expected response:
```json
{
  "passengerId": 1,
  "poolId": 1,
  "status": "MATCHED",
  "estimatedPrice": 187.5,
  "actualPrice": 187.5,
  "totalDistance": 25.5,
  "deviation": 0.0,
  "poolSize": 1,
  "coPassengers": [],
  "createdAt": "2024-02-15T10:30:00",
  "matchedAt": "2024-02-15T10:30:01",
  "message": "Ride request processed successfully"
}
```

### Method 3: Using Postman

1. Import the collection from `docs/postman_collection.json`
2. Use the pre-configured requests

## Running Tests

### Run All Tests
```bash
mvn test
```

### Run Specific Test
```bash
mvn test -Dtest=RidePoolingServiceTest
```

### Run with Coverage
```bash
mvn clean test jacoco:report
```

Coverage report will be in: `target/site/jacoco/index.html`

## Configuration

### Default Configuration (application.yml)

Key settings you might want to modify:

```yaml
server:
  port: 8080  # Change application port

app:
  pooling:
    max-cab-capacity: 4              # Max passengers per cab
    max-luggage-capacity: 6          # Max luggage pieces
    detour-tolerance-percent: 30     # Default detour tolerance
    matching-radius-km: 5.0          # Matching radius
    
  pricing:
    base-fare: 50.0                  # Base fare in currency
    per-km-rate: 10.0                # Rate per kilometer
    surge-multiplier-peak: 1.5       # Peak hour multiplier
    pooling-discount-percent: 25.0   # Pooling discount
```

### Environment Variables

Override configuration using environment variables:

```bash
# Change port
export SERVER_PORT=9090

# Change database
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/ridepooling
export SPRING_DATASOURCE_USERNAME=postgres
export SPRING_DATASOURCE_PASSWORD=password

# Run application
mvn spring-boot:run
```

### Profile-based Configuration

Create `application-prod.yml` for production:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://prod-db:5432/ridepooling
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  jpa:
    hibernate:
      ddl-auto: validate  # Don't auto-create in production
```

Run with profile:
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=prod
```

## Production Setup

### 1. Database Setup (PostgreSQL)

```bash
# Install PostgreSQL
# Ubuntu/Debian
sudo apt-get install postgresql

# macOS
brew install postgresql

# Start PostgreSQL
sudo service postgresql start

# Create database
sudo -u postgres psql
CREATE DATABASE ridepooling;
CREATE USER ridepooling_user WITH PASSWORD 'secure_password';
GRANT ALL PRIVILEGES ON DATABASE ridepooling TO ridepooling_user;
\q
```

### 2. Update Configuration

Edit `application-prod.yml`:
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/ridepooling
    username: ridepooling_user
    password: secure_password
  jpa:
    hibernate:
      ddl-auto: update
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect
```

### 3. Build Production JAR

```bash
# Build with production profile
mvn clean package -DskipTests -Pprod

# Run
java -jar target/ride-pooling-1.0.0.jar --spring.profiles.active=prod
```

### 4. Run as Service (Linux)

Create systemd service: `/etc/systemd/system/ride-pooling.service`

```ini
[Unit]
Description=Airport Ride Pooling Service
After=network.target

[Service]
Type=simple
User=ridepooling
WorkingDirectory=/opt/ride-pooling
ExecStart=/usr/bin/java -jar /opt/ride-pooling/ride-pooling-1.0.0.jar
Restart=on-failure
RestartSec=10

[Install]
WantedBy=multi-user.target
```

Enable and start:
```bash
sudo systemctl daemon-reload
sudo systemctl enable ride-pooling
sudo systemctl start ride-pooling
sudo systemctl status ride-pooling
```

## Monitoring & Debugging

### View Logs

```bash
# Real-time logs
tail -f logs/spring-boot.log

# With Maven
mvn spring-boot:run | tee application.log
```

### Actuator Endpoints

```bash
# Health
curl http://localhost:8080/actuator/health

# Metrics
curl http://localhost:8080/actuator/metrics

# Thread pool stats
curl http://localhost:8080/actuator/metrics/executor.pool.size
curl http://localhost:8080/actuator/metrics/executor.queue.size

# JVM memory
curl http://localhost:8080/actuator/metrics/jvm.memory.used
```

### Database Queries

Access H2 console: http://localhost:8080/h2-console

Useful queries:
```sql
-- View all pools
SELECT * FROM ride_pools ORDER BY created_at DESC;

-- View all passengers
SELECT * FROM passengers ORDER BY created_at DESC;

-- Active pools
SELECT * FROM ride_pools WHERE status IN ('FORMING', 'CONFIRMED');

-- Waiting passengers
SELECT * FROM passengers WHERE status = 'WAITING';
```

## Load Testing

### Using Apache Bench

```bash
# Create request file
cat > request.json << EOF
{
  "name": "Test User",
  "phoneNumber": "1234567890",
  "pickupLatitude": 28.5562,
  "pickupLongitude": 77.1000,
  "dropLatitude": 28.6139,
  "dropLongitude": 77.2090,
  "luggageCount": 2,
  "seatCount": 1,
  "detourTolerancePercent": 30.0
}
EOF

# Run load test: 1000 requests, 100 concurrent
ab -n 1000 -c 100 -T 'application/json' \
   -p request.json \
   http://localhost:8080/api/v1/rides/request
```

### Using JMeter

1. Download JMeter: https://jmeter.apache.org/
2. Create Thread Group: 100 threads, 10 loop count
3. Add HTTP Request sampler
4. Configure endpoint and payload
5. Run test
6. View results

## Troubleshooting

### Issue: Port 8080 already in use

**Solution 1**: Change port
```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=9090
```

**Solution 2**: Kill process
```bash
# Linux/Mac
lsof -ti:8080 | xargs kill -9

# Windows
netstat -ano | findstr :8080
taskkill /PID <PID> /F
```

### Issue: Out of Memory

**Solution**: Increase heap size
```bash
java -Xmx2g -jar target/ride-pooling-1.0.0.jar
```

### Issue: Database connection errors

**Check**:
1. Database is running
2. Credentials are correct
3. Database exists
4. Network connectivity

**Debug**:
```yaml
logging:
  level:
    org.hibernate: DEBUG
    org.springframework.jdbc: DEBUG
```

### Issue: Slow performance

**Check**:
1. Database indexes are created
2. Connection pool size
3. Thread pool configuration
4. JVM memory settings

**Monitor**:
```bash
# Thread dump
jstack <PID>

# Heap dump
jmap -dump:format=b,file=heap.bin <PID>
```

## Common Tasks

### Reset Database

```bash
# H2 (in-memory) - just restart application
mvn spring-boot:run

# PostgreSQL
psql -U ridepooling_user -d ridepooling
DROP SCHEMA public CASCADE;
CREATE SCHEMA public;
\q
```

### Change Log Level

Runtime (via Actuator):
```bash
curl -X POST http://localhost:8080/actuator/loggers/com.airport.ridepooling \
  -H "Content-Type: application/json" \
  -d '{"configuredLevel": "DEBUG"}'
```

### Export Data

```bash
# From H2
# Use H2 console: Tools > Backup

# From PostgreSQL
pg_dump -U ridepooling_user ridepooling > backup.sql
```

## Performance Tuning

### JVM Options

```bash
java -XX:+UseG1GC \
     -XX:MaxGCPauseMillis=200 \
     -Xms1g \
     -Xmx2g \
     -XX:+HeapDumpOnOutOfMemoryError \
     -jar target/ride-pooling-1.0.0.jar
```

### Database Connection Pool

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      connection-timeout: 30000
      idle-timeout: 600000
      max-lifetime: 1800000
```

## Next Steps

1. **Explore API**: Use Swagger UI to test all endpoints
2. **Review Code**: Check out the algorithm in `RideMatchingAlgorithm.java`
3. **Run Tests**: Execute `mvn test` to see test coverage
4. **Monitor**: Check actuator endpoints for metrics
5. **Customize**: Modify `application.yml` for your needs

## Support

For issues or questions:
- Check documentation in `/docs` folder
- Review code comments
- Check logs for errors
- Enable DEBUG logging for detailed traces

---

**Happy Coding! 🚀**
