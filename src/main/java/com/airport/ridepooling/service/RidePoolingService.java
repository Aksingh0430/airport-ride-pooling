package com.airport.ridepooling.service;

import com.airport.ridepooling.algorithm.RideMatchingAlgorithm;
import com.airport.ridepooling.dto.PoolResponse;
import com.airport.ridepooling.dto.RideRequest;
import com.airport.ridepooling.dto.RideResponse;
import com.airport.ridepooling.model.*;
import com.airport.ridepooling.repository.PassengerRepository;
import com.airport.ridepooling.repository.RidePoolRepository;
import com.airport.ridepooling.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Main Ride Pooling Service with concurrency handling
 * 
 * Concurrency Strategy:
 * 1. Optimistic Locking: Using @Version on entities
 * 2. Pessimistic Locking: For critical sections (matching)
 * 3. Transaction Isolation: REPEATABLE_READ for consistency
 * 4. Retry Mechanism: For OptimisticLockingFailureException
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RidePoolingService {
    
    private final PassengerRepository passengerRepository;
    private final RidePoolRepository poolRepository;
    private final RideMatchingAlgorithm matchingAlgorithm;
    private final PricingService pricingService;
    
    // ReentrantLock for thread-safe matching operations
    private final ReentrantLock matchingLock = new ReentrantLock();
    
    @Value("${app.pooling.max-cab-capacity:4}")
    private Integer maxCabCapacity;
    
    @Value("${app.pooling.max-luggage-capacity:6}")
    private Integer maxLuggageCapacity;
    
    @Value("${app.pooling.detour-tolerance-percent:30}")
    private Double defaultDetourTolerance;
    
    @Value("${app.pooling.matching-radius-km:5.0}")
    private Double matchingRadiusKm;
    
    @Value("${app.pooling.max-wait-time-minutes:10}")
    private Integer maxWaitTimeMinutes;
    
    private static final int MAX_RETRY_ATTEMPTS = 3;
    
    /**
     * Request a ride with automatic pooling
     * Handles concurrent requests safely
     */
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public RideResponse requestRide(RideRequest request) {
        log.info("Processing ride request for: {}", request.getName());
        
        // Create passenger entity
        Passenger passenger = createPassenger(request);
        passenger = passengerRepository.save(passenger);
        
        // Try to match with existing pool (with retry for concurrency)
        RideResponse response = tryMatchWithRetry(passenger);
        
        return response;
    }
    
    /**
     * Try matching with retry mechanism for handling concurrent updates
     */
    private RideResponse tryMatchWithRetry(Passenger passenger) {
        int attempts = 0;
        
        while (attempts < MAX_RETRY_ATTEMPTS) {
            try {
                return performMatching(passenger);
            } catch (OptimisticLockingFailureException e) {
                attempts++;
                log.warn("Optimistic locking conflict, retry attempt {}/{}", 
                         attempts, MAX_RETRY_ATTEMPTS);
                
                if (attempts >= MAX_RETRY_ATTEMPTS) {
                    log.error("Max retry attempts reached, creating new pool");
                    return createNewPool(passenger);
                }
                
                // Brief sleep before retry
                try {
                    Thread.sleep(50 * attempts); // Exponential backoff
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Interrupted during retry", ie);
                }
            }
        }
        
        return createNewPool(passenger);
    }
    
    /**
     * Perform actual matching logic with locking
     */
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    protected RideResponse performMatching(Passenger passenger) {
        // Acquire lock for thread-safe matching
        matchingLock.lock();
        try {
            log.debug("Acquired matching lock for passenger: {}", passenger.getId());
            
            // Get available pools with pessimistic lock
            List<RidePool> availablePools = poolRepository.findAvailablePools(maxCabCapacity);
            
            if (availablePools.isEmpty()) {
                log.info("No available pools, creating new pool");
                return createNewPool(passenger);
            }
            
            // Find best match using algorithm
            Optional<RideMatchingAlgorithm.MatchResult> matchResult = 
                matchingAlgorithm.findBestMatch(
                    passenger, 
                    availablePools, 
                    maxCabCapacity, 
                    maxLuggageCapacity,
                    matchingRadiusKm
                );
            
            if (matchResult.isPresent()) {
                log.info("Match found for passenger: {}", passenger.getId());
                return addToExistingPool(passenger, matchResult.get());
            } else {
                log.info("No suitable match found, creating new pool");
                return createNewPool(passenger);
            }
            
        } finally {
            matchingLock.unlock();
            log.debug("Released matching lock");
        }
    }
    
    /**
     * Create a new passenger from request
     */
    private Passenger createPassenger(RideRequest request) {
        return Passenger.builder()
                .name(request.getName())
                .phoneNumber(request.getPhoneNumber())
                .pickupLatitude(request.getPickupLatitude())
                .pickupLongitude(request.getPickupLongitude())
                .dropLatitude(request.getDropLatitude())
                .dropLongitude(request.getDropLongitude())
                .luggageCount(request.getLuggageCount())
                .seatCount(request.getSeatCount())
                .detourTolerancePercent(
                    request.getDetourTolerancePercent() != null ? 
                    request.getDetourTolerancePercent() : 
                    defaultDetourTolerance
                )
                .status(PassengerStatus.WAITING)
                .build();
    }
    
    /**
     * Create a new pool for passenger
     */
    @Transactional
    protected RideResponse createNewPool(Passenger passenger) {
        double directDistance = GeoUtils.haversineDistance(
            passenger.getPickupLatitude(), passenger.getPickupLongitude(),
            passenger.getDropLatitude(), passenger.getDropLongitude()
        );
        
        // Calculate pricing
        long activeRequests = passengerRepository.countActiveRequests();
        long availablePools = poolRepository.countAvailablePools();
        double demandFactor = pricingService.calculateDemandFactor(
            (int) activeRequests, 
            (int) availablePools
        );
        
        double price = pricingService.calculatePrice(
            directDistance, 
            1, 
            LocalDateTime.now(), 
            demandFactor
        );
        
        RidePool pool = RidePool.builder()
                .totalDistance(directDistance)
                .totalDeviation(0.0)
                .basePrice(price)
                .finalPrice(price)
                .status(PoolStatus.FORMING)
                .build();
        
        pool.addPassenger(passenger);
        pool = poolRepository.save(pool);
        
        passenger.setStatus(PassengerStatus.MATCHED);
        passenger.setMatchedAt(LocalDateTime.now());
        passenger.setPool(pool);
        passengerRepository.save(passenger);
        
        log.info("Created new pool {} for passenger {}", pool.getId(), passenger.getId());
        
        return buildRideResponse(passenger, pool, price);
    }
    
    /**
     * Add passenger to existing pool
     */
    @Transactional
    protected RideResponse addToExistingPool(
            Passenger passenger, 
            RideMatchingAlgorithm.MatchResult matchResult) {
        
        RidePool pool = matchResult.getPool();
        
        // Re-fetch with pessimistic lock to prevent concurrent modifications
        pool = poolRepository.findByIdWithLock(pool.getId())
                .orElseThrow(() -> new RuntimeException("Pool not found"));
        
        // Double-check capacity (race condition check)
        if (!pool.canAccommodate(
                passenger.getSeatCount(), 
                passenger.getLuggageCount(), 
                maxCabCapacity, 
                maxLuggageCapacity)) {
            log.warn("Pool capacity changed, creating new pool");
            return createNewPool(passenger);
        }
        
        // Update pool
        pool.addPassenger(passenger);
        pool.setTotalDistance(matchResult.getRouteInfo().getTotalDistance());
        
        // Recalculate pricing
        long activeRequests = passengerRepository.countActiveRequests();
        long availablePools = poolRepository.countAvailablePools();
        double demandFactor = pricingService.calculateDemandFactor(
            (int) activeRequests, 
            (int) availablePools
        );
        
        double newPrice = pricingService.calculatePrice(
            pool.getTotalDistance(),
            pool.getPassengers().size(),
            LocalDateTime.now(),
            demandFactor
        );
        
        pool.setFinalPrice(newPrice);
        poolRepository.save(pool);
        
        // Update passenger
        passenger.setStatus(PassengerStatus.MATCHED);
        passenger.setMatchedAt(LocalDateTime.now());
        passengerRepository.save(passenger);
        
        log.info("Added passenger {} to pool {}", passenger.getId(), pool.getId());
        
        return buildRideResponse(passenger, pool, newPrice);
    }
    
    /**
     * Cancel a ride request
     */
    @Transactional
    public RideResponse cancelRide(Long passengerId) {
        Passenger passenger = passengerRepository.findByIdWithLock(passengerId)
                .orElseThrow(() -> new RuntimeException("Passenger not found"));
        
        if (passenger.getStatus() == PassengerStatus.CANCELLED ||
            passenger.getStatus() == PassengerStatus.COMPLETED) {
            throw new RuntimeException("Cannot cancel ride in current status");
        }
        
        RidePool pool = passenger.getPool();
        
        if (pool != null) {
            // Re-fetch pool with lock
            pool = poolRepository.findByIdWithLock(pool.getId())
                    .orElseThrow(() -> new RuntimeException("Pool not found"));
            
            pool.removePassenger(passenger);
            
            if (pool.getPassengers().isEmpty()) {
                // Delete pool if no passengers left
                pool.setStatus(PoolStatus.CANCELLED);
                poolRepository.save(pool);
                log.info("Pool {} cancelled as last passenger left", pool.getId());
            } else {
                // Recalculate route and pricing without the cancelled passenger
                // Create a temporary passenger list without using the algorithm
                double totalDistance = 0.0;
                List<Passenger> remainingPassengers = pool.getPassengers();
                
                if (!remainingPassengers.isEmpty()) {
                    // Simple distance calculation for remaining passengers
                    for (Passenger p : remainingPassengers) {
                        double distance = GeoUtils.haversineDistance(
                            p.getPickupLatitude(), p.getPickupLongitude(),
                            p.getDropLatitude(), p.getDropLongitude()
                        );
                        totalDistance += distance;
                    }
                    pool.setTotalDistance(totalDistance);
                }
                
                long activeRequests = passengerRepository.countActiveRequests();
                long availablePools = poolRepository.countAvailablePools();
                double demandFactor = pricingService.calculateDemandFactor(
                    (int) activeRequests, 
                    (int) availablePools
                );
                
                double newPrice = pricingService.calculatePrice(
                    pool.getTotalDistance(),
                    pool.getPassengers().size(),
                    LocalDateTime.now(),
                    demandFactor
                );
                
                pool.setFinalPrice(newPrice);
                poolRepository.save(pool);
                log.info("Pool {} updated after passenger {} cancellation", 
                         pool.getId(), passengerId);
            }
        }
        
        passenger.setStatus(PassengerStatus.CANCELLED);
        passenger.setCancelledAt(LocalDateTime.now());
        passenger.setPool(null);
        passengerRepository.save(passenger);
        
        log.info("Ride cancelled for passenger: {}", passengerId);
        
        return RideResponse.builder()
                .passengerId(passengerId)
                .status("CANCELLED")
                .message("Ride cancelled successfully")
                .build();
    }
    
    /**
     * Get ride status
     */
    @Transactional(readOnly = true)
    public RideResponse getRideStatus(Long passengerId) {
        Passenger passenger = passengerRepository.findById(passengerId)
                .orElseThrow(() -> new RuntimeException("Passenger not found"));
        
        RidePool pool = passenger.getPool();
        
        if (pool == null) {
            return RideResponse.builder()
                    .passengerId(passengerId)
                    .status(passenger.getStatus().name())
                    .message("No pool assigned")
                    .build();
        }
        
        double pricePerPassenger = pool.getFinalPrice();
        
        return buildRideResponse(passenger, pool, pricePerPassenger);
    }
    
    /**
     * Get pool details
     */
    @Transactional(readOnly = true)
    public PoolResponse getPoolDetails(Long poolId) {
        RidePool pool = poolRepository.findById(poolId)
                .orElseThrow(() -> new RuntimeException("Pool not found"));
        
        List<RideResponse.PassengerInfo> passengerInfos = pool.getPassengers().stream()
                .map(p -> RideResponse.PassengerInfo.builder()
                        .passengerId(p.getId())
                        .name(p.getName())
                        .pickupLat(p.getPickupLatitude())
                        .pickupLng(p.getPickupLongitude())
                        .dropLat(p.getDropLatitude())
                        .dropLng(p.getDropLongitude())
                        .build())
                .collect(Collectors.toList());
        
        return PoolResponse.builder()
                .poolId(pool.getId())
                .status(pool.getStatus().name())
                .passengerCount(pool.getPassengers().size())
                .totalSeats(pool.getCurrentSeats())
                .totalLuggage(pool.getCurrentLuggage())
                .totalDistance(pool.getTotalDistance())
                .totalDeviation(pool.getTotalDeviation())
                .basePrice(pool.getBasePrice())
                .finalPrice(pool.getFinalPrice())
                .passengers(passengerInfos)
                .createdAt(pool.getCreatedAt())
                .completedAt(pool.getCompletedAt())
                .build();
    }
    
    /**
     * Build ride response
     */
    private RideResponse buildRideResponse(Passenger passenger, RidePool pool, double price) {
        List<RideResponse.PassengerInfo> coPassengers = pool.getPassengers().stream()
                .filter(p -> !p.getId().equals(passenger.getId()))
                .map(p -> RideResponse.PassengerInfo.builder()
                        .passengerId(p.getId())
                        .name(p.getName())
                        .pickupLat(p.getPickupLatitude())
                        .pickupLng(p.getPickupLongitude())
                        .dropLat(p.getDropLatitude())
                        .dropLng(p.getDropLongitude())
                        .build())
                .collect(Collectors.toList());
        
        double directDistance = GeoUtils.haversineDistance(
            passenger.getPickupLatitude(), passenger.getPickupLongitude(),
            passenger.getDropLatitude(), passenger.getDropLongitude()
        );
        
        double deviation = pool.getTotalDistance() > 0 ? 
            ((pool.getTotalDistance() - directDistance) / directDistance) * 100 : 0;
        
        return RideResponse.builder()
                .passengerId(passenger.getId())
                .poolId(pool.getId())
                .status(passenger.getStatus().name())
                .estimatedPrice(price)
                .actualPrice(price)
                .totalDistance(pool.getTotalDistance())
                .deviation(deviation)
                .poolSize(pool.getPassengers().size())
                .coPassengers(coPassengers)
                .createdAt(passenger.getCreatedAt())
                .matchedAt(passenger.getMatchedAt())
                .message("Ride request processed successfully")
                .build();
    }
    
    /**
     * Scheduled cleanup of stale requests and pools
     * Runs every 5 minutes
     */
    @Scheduled(fixedDelayString = "${app.pooling.cleanup-interval-minutes:5}0000")
    @Transactional
    public void cleanupStaleRequests() {
        log.info("Running scheduled cleanup");
        
        LocalDateTime timeout = LocalDateTime.now().minusMinutes(maxWaitTimeMinutes);
        
        // Cleanup timed-out passengers
        List<Passenger> timedOutPassengers = passengerRepository.findTimedOutPassengers(timeout);
        for (Passenger passenger : timedOutPassengers) {
            try {
                cancelRide(passenger.getId());
                log.info("Cancelled timed-out passenger: {}", passenger.getId());
            } catch (Exception e) {
                log.error("Error cancelling passenger: {}", passenger.getId(), e);
            }
        }
        
        // Cleanup stale forming pools
        List<RidePool> stalePools = poolRepository.findStaleFormingPools(timeout);
        for (RidePool pool : stalePools) {
            pool.setStatus(PoolStatus.CANCELLED);
            poolRepository.save(pool);
            log.info("Cancelled stale pool: {}", pool.getId());
        }
        
        log.info("Cleanup completed. Cancelled {} passengers and {} pools", 
                 timedOutPassengers.size(), stalePools.size());
    }
}
