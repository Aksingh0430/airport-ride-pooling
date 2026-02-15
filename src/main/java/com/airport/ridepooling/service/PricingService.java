package com.airport.ridepooling.service;

import com.airport.ridepooling.model.Passenger;
import com.airport.ridepooling.model.RidePool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Dynamic Pricing Service
 * 
 * Pricing Formula:
 * BasePrice = BaseFare + (Distance × PerKmRate)
 * 
 * Multipliers:
 * - Peak Hour Surge (7-10 AM, 5-8 PM): 1.5x
 * - Normal Hours: 1.0x
 * - Demand Surge: Based on active requests/available pools ratio
 * - Pooling Discount: 25% off for shared rides
 * 
 * Final Price = BasePrice × SurgeMultiplier × (1 - PoolingDiscount)
 * Per Passenger Price = Final Price / Number of Passengers
 */
@Slf4j
@Service
public class PricingService {
    
    @Value("${app.pricing.base-fare:50.0}")
    private Double baseFare;
    
    @Value("${app.pricing.per-km-rate:10.0}")
    private Double perKmRate;
    
    @Value("${app.pricing.surge-multiplier-peak:1.5}")
    private Double surgeMultiplierPeak;
    
    @Value("${app.pricing.surge-multiplier-normal:1.0}")
    private Double surgeMultiplierNormal;
    
    @Value("${app.pricing.pooling-discount-percent:25.0}")
    private Double poolingDiscountPercent;
    
    /**
     * Calculate price for a ride pool
     * 
     * @param distance Total distance in km
     * @param passengerCount Number of passengers in pool
     * @param timestamp Request timestamp
     * @param demandFactor Current demand factor (0.0 to 2.0)
     * @return Price per passenger
     */
    public double calculatePrice(
            double distance, 
            int passengerCount, 
            LocalDateTime timestamp,
            double demandFactor) {
        
        // Base price calculation
        double basePrice = baseFare + (distance * perKmRate);
        log.debug("Base price: {} (baseFare: {}, distance: {}, perKmRate: {})", 
                  basePrice, baseFare, distance, perKmRate);
        
        // Time-based surge
        double timeSurge = calculateTimeSurge(timestamp);
        log.debug("Time surge multiplier: {}", timeSurge);
        
        // Demand-based surge (0.8 to 2.0)
        double demandSurge = Math.min(2.0, Math.max(0.8, demandFactor));
        log.debug("Demand surge multiplier: {}", demandSurge);
        
        // Combined surge
        double totalSurge = timeSurge * demandSurge;
        
        // Apply surge
        double surgedPrice = basePrice * totalSurge;
        log.debug("Surged price: {} (surge: {})", surgedPrice, totalSurge);
        
        // Apply pooling discount if multiple passengers
        double finalPrice = surgedPrice;
        if (passengerCount > 1) {
            double discount = 1.0 - (poolingDiscountPercent / 100.0);
            finalPrice = surgedPrice * discount;
            log.debug("Pooling discount applied: {}% -> Final price: {}", 
                      poolingDiscountPercent, finalPrice);
        }
        
        // Price per passenger
        double pricePerPassenger = finalPrice / passengerCount;
        log.info("Final price per passenger: {} (total: {}, passengers: {})", 
                 pricePerPassenger, finalPrice, passengerCount);
        
        return Math.round(pricePerPassenger * 100.0) / 100.0; // Round to 2 decimals
    }
    
    /**
     * Calculate time-based surge multiplier
     * Peak hours: 7-10 AM, 5-8 PM
     */
    private double calculateTimeSurge(LocalDateTime timestamp) {
        LocalTime time = timestamp.toLocalTime();
        int hour = time.getHour();
        
        // Morning peak: 7-10 AM
        if (hour >= 7 && hour < 10) {
            return surgeMultiplierPeak;
        }
        
        // Evening peak: 5-8 PM
        if (hour >= 17 && hour < 20) {
            return surgeMultiplierPeak;
        }
        
        // Normal hours
        return surgeMultiplierNormal;
    }
    
    /**
     * Calculate demand factor based on system load
     * 
     * @param activeRequests Number of active ride requests
     * @param availablePools Number of available pools
     * @return Demand factor (0.8 to 2.0)
     */
    public double calculateDemandFactor(int activeRequests, int availablePools) {
        if (availablePools == 0) {
            return 2.0; // Maximum surge when no pools available
        }
        
        double ratio = (double) activeRequests / availablePools;
        
        // Map ratio to surge multiplier
        // ratio < 1: Low demand (0.8x)
        // ratio = 1: Normal demand (1.0x)
        // ratio > 5: High demand (2.0x)
        
        if (ratio < 1.0) {
            return 0.8 + (ratio * 0.2); // 0.8 to 1.0
        } else if (ratio <= 5.0) {
            return 1.0 + ((ratio - 1.0) / 4.0); // 1.0 to 2.0
        } else {
            return 2.0; // Cap at 2.0x
        }
    }
    
    /**
     * Estimate price for a new ride request
     */
    public double estimatePrice(double distance, boolean isPooled) {
        double basePrice = baseFare + (distance * perKmRate);
        
        // Assume normal surge
        double estimatedPrice = basePrice * surgeMultiplierNormal;
        
        // Apply pooling discount if requested
        if (isPooled) {
            double discount = 1.0 - (poolingDiscountPercent / 100.0);
            estimatedPrice = estimatedPrice * discount;
        }
        
        return Math.round(estimatedPrice * 100.0) / 100.0;
    }
}
