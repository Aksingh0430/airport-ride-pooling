package com.airport.ridepooling.algorithm;

import com.airport.ridepooling.model.Passenger;
import com.airport.ridepooling.model.RidePool;
import com.airport.ridepooling.util.GeoUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Core ride matching algorithm using Graph-based approach with Greedy optimization
 * 
 * Algorithm Complexity Analysis:
 * - Time Complexity: O(P * R * log R) where P = passengers, R = existing pools
 * - Space Complexity: O(P + R)
 * 
 * Approach:
 * 1. Build compatibility graph between passenger and pools
 * 2. Calculate matching score based on:
 *    - Route deviation
 *    - Capacity constraints
 *    - Geographical proximity
 * 3. Use greedy selection for best match
 * 4. Optimize route using nearest neighbor heuristic
 */
@Slf4j
@Component
public class RideMatchingAlgorithm {
    
    private static final double EARTH_RADIUS_KM = 6371.0;
    
    /**
     * Find best matching pool for a passenger
     * Time Complexity: O(R * P) where R = pools, P = passengers per pool
     */
    public Optional<MatchResult> findBestMatch(
            Passenger newPassenger, 
            List<RidePool> availablePools,
            int maxSeats,
            int maxLuggage,
            double matchingRadiusKm) {
        
        List<MatchResult> candidates = new ArrayList<>();
        
        // Filter and score each pool - O(R)
        for (RidePool pool : availablePools) {
            // Check capacity constraints - O(1)
            if (!pool.canAccommodate(
                    newPassenger.getSeatCount(), 
                    newPassenger.getLuggageCount(), 
                    maxSeats, 
                    maxLuggage)) {
                continue;
            }
            
            // Calculate route deviation - O(P) where P = passengers in pool
            RouteInfo newRoute = calculateOptimalRoute(pool, newPassenger);
            
            // Check detour tolerance for all passengers - O(P)
            if (!isWithinDetourTolerance(pool, newPassenger, newRoute)) {
                continue;
            }
            
            // Check geographical proximity - O(P)
            if (!isWithinMatchingRadius(pool, newPassenger, matchingRadiusKm)) {
                continue;
            }
            
            // Calculate matching score - O(1)
            double score = calculateMatchScore(pool, newPassenger, newRoute);
            
            candidates.add(new MatchResult(pool, newRoute, score));
        }
        
        // Sort by score and return best match - O(R log R)
        return candidates.stream()
                .max(Comparator.comparingDouble(MatchResult::getScore));
    }
    
    /**
     * Calculate optimal route using Nearest Neighbor TSP heuristic
     * Time Complexity: O(N^2) where N = number of waypoints
     */
    public RouteInfo calculateOptimalRoute(RidePool pool, Passenger newPassenger) {
        List<Waypoint> waypoints = new ArrayList<>();
        
        // Add all pickup points
        for (Passenger p : pool.getPassengers()) {
            waypoints.add(new Waypoint(
                p.getId(), 
                p.getPickupLatitude(), 
                p.getPickupLongitude(), 
                WaypointType.PICKUP
            ));
        }
        waypoints.add(new Waypoint(
            newPassenger.getId(),
            newPassenger.getPickupLatitude(),
            newPassenger.getPickupLongitude(),
            WaypointType.PICKUP
        ));
        
        // Add all drop points
        for (Passenger p : pool.getPassengers()) {
            waypoints.add(new Waypoint(
                p.getId(),
                p.getDropLatitude(),
                p.getDropLongitude(),
                WaypointType.DROP
            ));
        }
        waypoints.add(new Waypoint(
            newPassenger.getId(),
            newPassenger.getPickupLatitude(),
            newPassenger.getPickupLongitude(),
            WaypointType.DROP
        ));
        
        // Use nearest neighbor to find optimal order - O(N^2)
        List<Waypoint> optimizedRoute = nearestNeighborTSP(waypoints);
        
        // Calculate total distance - O(N)
        double totalDistance = 0.0;
        for (int i = 0; i < optimizedRoute.size() - 1; i++) {
            totalDistance += GeoUtils.haversineDistance(
                optimizedRoute.get(i).getLat(),
                optimizedRoute.get(i).getLng(),
                optimizedRoute.get(i + 1).getLat(),
                optimizedRoute.get(i + 1).getLng()
            );
        }
        
        return new RouteInfo(optimizedRoute, totalDistance);
    }
    
    /**
     * Nearest Neighbor TSP approximation
     * Time Complexity: O(N^2)
     */
    private List<Waypoint> nearestNeighborTSP(List<Waypoint> waypoints) {
        if (waypoints.isEmpty()) {
            return new ArrayList<>();
        }
        
        List<Waypoint> unvisited = new ArrayList<>(waypoints);
        List<Waypoint> route = new ArrayList<>();
        
        // Start with first waypoint
        Waypoint current = unvisited.remove(0);
        route.add(current);
        
        // Greedily select nearest unvisited waypoint - O(N^2)
        while (!unvisited.isEmpty()) {
            Waypoint nearest = null;
            double minDistance = Double.MAX_VALUE;
            
            for (Waypoint candidate : unvisited) {
                double distance = GeoUtils.haversineDistance(
                    current.getLat(), current.getLng(),
                    candidate.getLat(), candidate.getLng()
                );
                
                if (distance < minDistance) {
                    minDistance = distance;
                    nearest = candidate;
                }
            }
            
            if (nearest != null) {
                route.add(nearest);
                unvisited.remove(nearest);
                current = nearest;
            }
        }
        
        return route;
    }
    
    /**
     * Check if route deviation is within tolerance for all passengers
     * Time Complexity: O(P)
     */
    private boolean isWithinDetourTolerance(
            RidePool pool, 
            Passenger newPassenger, 
            RouteInfo newRoute) {
        
        // Check for existing passengers
        for (Passenger p : pool.getPassengers()) {
            double directDistance = GeoUtils.haversineDistance(
                p.getPickupLatitude(), p.getPickupLongitude(),
                p.getDropLatitude(), p.getDropLongitude()
            );
            
            double actualDistance = calculatePassengerDistance(p, newRoute);
            double deviation = ((actualDistance - directDistance) / directDistance) * 100;
            
            if (deviation > p.getDetourTolerancePercent()) {
                return false;
            }
        }
        
        // Check for new passenger
        double directDistance = GeoUtils.haversineDistance(
            newPassenger.getPickupLatitude(), newPassenger.getPickupLongitude(),
            newPassenger.getDropLatitude(), newPassenger.getDropLongitude()
        );
        
        double actualDistance = calculatePassengerDistance(newPassenger, newRoute);
        double deviation = ((actualDistance - directDistance) / directDistance) * 100;
        
        return deviation <= newPassenger.getDetourTolerancePercent();
    }
    
    /**
     * Calculate actual distance for a passenger in the route
     */
    private double calculatePassengerDistance(Passenger p, RouteInfo route) {
        List<Waypoint> waypoints = route.getWaypoints();
        int pickupIdx = -1, dropIdx = -1;
        
        for (int i = 0; i < waypoints.size(); i++) {
            Waypoint w = waypoints.get(i);
            if (w.getPassengerId().equals(p.getId())) {
                if (w.getType() == WaypointType.PICKUP) {
                    pickupIdx = i;
                } else {
                    dropIdx = i;
                }
            }
        }
        
        if (pickupIdx == -1 || dropIdx == -1) {
            return 0.0;
        }
        
        double distance = 0.0;
        for (int i = pickupIdx; i < dropIdx; i++) {
            distance += GeoUtils.haversineDistance(
                waypoints.get(i).getLat(), waypoints.get(i).getLng(),
                waypoints.get(i + 1).getLat(), waypoints.get(i + 1).getLng()
            );
        }
        
        return distance;
    }
    
    /**
     * Check if passenger is within matching radius of pool
     */
    private boolean isWithinMatchingRadius(
            RidePool pool, 
            Passenger newPassenger, 
            double radiusKm) {
        
        for (Passenger p : pool.getPassengers()) {
            double pickupDistance = GeoUtils.haversineDistance(
                p.getPickupLatitude(), p.getPickupLongitude(),
                newPassenger.getPickupLatitude(), newPassenger.getPickupLongitude()
            );
            
            if (pickupDistance <= radiusKm) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * Calculate matching score based on multiple factors
     * Higher score = better match
     */
    private double calculateMatchScore(
            RidePool pool, 
            Passenger newPassenger, 
            RouteInfo newRoute) {
        
        double score = 0.0;
        
        // Factor 1: Minimize total distance (weight: 40%)
        double distanceScore = 1.0 / (1.0 + newRoute.getTotalDistance());
        score += distanceScore * 0.4;
        
        // Factor 2: Maximize capacity utilization (weight: 30%)
        int totalSeats = pool.getCurrentSeats() + newPassenger.getSeatCount();
        double capacityScore = totalSeats / 4.0;
        score += capacityScore * 0.3;
        
        // Factor 3: Minimize deviation (weight: 20%)
        double avgDeviation = calculateAverageDeviation(pool, newPassenger, newRoute);
        double deviationScore = 1.0 / (1.0 + avgDeviation);
        score += deviationScore * 0.2;
        
        // Factor 4: Geographical proximity (weight: 10%)
        double proximityScore = calculateProximityScore(pool, newPassenger);
        score += proximityScore * 0.1;
        
        return score;
    }
    
    private double calculateAverageDeviation(RidePool pool, Passenger newPassenger, RouteInfo route) {
        double totalDeviation = 0.0;
        int count = 0;
        
        for (Passenger p : pool.getPassengers()) {
            double directDistance = GeoUtils.haversineDistance(
                p.getPickupLatitude(), p.getPickupLongitude(),
                p.getDropLatitude(), p.getDropLongitude()
            );
            double actualDistance = calculatePassengerDistance(p, route);
            totalDeviation += ((actualDistance - directDistance) / directDistance) * 100;
            count++;
        }
        
        double directDistance = GeoUtils.haversineDistance(
            newPassenger.getPickupLatitude(), newPassenger.getPickupLongitude(),
            newPassenger.getDropLatitude(), newPassenger.getDropLongitude()
        );
        double actualDistance = calculatePassengerDistance(newPassenger, route);
        totalDeviation += ((actualDistance - directDistance) / directDistance) * 100;
        count++;
        
        return totalDeviation / count;
    }
    
    private double calculateProximityScore(RidePool pool, Passenger newPassenger) {
        double minDistance = Double.MAX_VALUE;
        
        for (Passenger p : pool.getPassengers()) {
            double distance = GeoUtils.haversineDistance(
                p.getPickupLatitude(), p.getPickupLongitude(),
                newPassenger.getPickupLatitude(), newPassenger.getPickupLongitude()
            );
            minDistance = Math.min(minDistance, distance);
        }
        
        return 1.0 / (1.0 + minDistance);
    }
    
    // Inner classes
    public static class MatchResult {
        private final RidePool pool;
        private final RouteInfo routeInfo;
        private final double score;
        
        public MatchResult(RidePool pool, RouteInfo routeInfo, double score) {
            this.pool = pool;
            this.routeInfo = routeInfo;
            this.score = score;
        }
        
        public RidePool getPool() { return pool; }
        public RouteInfo getRouteInfo() { return routeInfo; }
        public double getScore() { return score; }
    }
    
    public static class RouteInfo {
        private final List<Waypoint> waypoints;
        private final double totalDistance;
        
        public RouteInfo(List<Waypoint> waypoints, double totalDistance) {
            this.waypoints = waypoints;
            this.totalDistance = totalDistance;
        }
        
        public List<Waypoint> getWaypoints() { return waypoints; }
        public double getTotalDistance() { return totalDistance; }
    }
    
    public static class Waypoint {
        private final Long passengerId;
        private final double lat;
        private final double lng;
        private final WaypointType type;
        
        public Waypoint(Long passengerId, double lat, double lng, WaypointType type) {
            this.passengerId = passengerId;
            this.lat = lat;
            this.lng = lng;
            this.type = type;
        }
        
        public Long getPassengerId() { return passengerId; }
        public double getLat() { return lat; }
        public double getLng() { return lng; }
        public WaypointType getType() { return type; }
    }
    
    public enum WaypointType {
        PICKUP, DROP
    }
}
