package com.airport.ridepooling.controller;

import com.airport.ridepooling.dto.PoolResponse;
import com.airport.ridepooling.dto.RideRequest;
import com.airport.ridepooling.dto.RideResponse;
import com.airport.ridepooling.service.RidePoolingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for Ride Pooling operations
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/rides")
@RequiredArgsConstructor
@Tag(name = "Ride Pooling", description = "APIs for ride pooling operations")
public class RidePoolingController {
    
    private final RidePoolingService ridePoolingService;
    
    @PostMapping("/request")
    @Operation(summary = "Request a new ride", 
               description = "Submit a ride request. System will automatically match with existing pools or create a new one.")
    public ResponseEntity<RideResponse> requestRide(
            @Valid @RequestBody RideRequest request) {
        log.info("Received ride request from: {}", request.getName());
        
        try {
            RideResponse response = ridePoolingService.requestRide(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (Exception e) {
            log.error("Error processing ride request", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(RideResponse.builder()
                            .message("Error processing request: " + e.getMessage())
                            .build());
        }
    }
    
    @GetMapping("/{passengerId}")
    @Operation(summary = "Get ride status", 
               description = "Get current status of a ride request")
    public ResponseEntity<RideResponse> getRideStatus(
            @Parameter(description = "Passenger ID")
            @PathVariable Long passengerId) {
        log.info("Getting ride status for passenger: {}", passengerId);
        
        try {
            RideResponse response = ridePoolingService.getRideStatus(passengerId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting ride status", e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(RideResponse.builder()
                            .message("Passenger not found: " + e.getMessage())
                            .build());
        }
    }
    
    @DeleteMapping("/{passengerId}")
    @Operation(summary = "Cancel a ride", 
               description = "Cancel a pending or matched ride request")
    public ResponseEntity<RideResponse> cancelRide(
            @Parameter(description = "Passenger ID")
            @PathVariable Long passengerId) {
        log.info("Cancelling ride for passenger: {}", passengerId);
        
        try {
            RideResponse response = ridePoolingService.cancelRide(passengerId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error cancelling ride", e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(RideResponse.builder()
                            .message("Error cancelling ride: " + e.getMessage())
                            .build());
        }
    }
    
    @GetMapping("/pool/{poolId}")
    @Operation(summary = "Get pool details", 
               description = "Get detailed information about a ride pool")
    public ResponseEntity<PoolResponse> getPoolDetails(
            @Parameter(description = "Pool ID")
            @PathVariable Long poolId) {
        log.info("Getting pool details for: {}", poolId);
        
        try {
            PoolResponse response = ridePoolingService.getPoolDetails(poolId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting pool details", e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
}
