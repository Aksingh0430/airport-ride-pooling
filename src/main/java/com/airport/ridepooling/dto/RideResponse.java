package com.airport.ridepooling.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RideResponse {
    
    private Long passengerId;
    private Long poolId;
    private String status;
    private Double estimatedPrice;
    private Double actualPrice;
    private Double totalDistance;
    private Double deviation;
    private Integer poolSize;
    private List<PassengerInfo> coPassengers;
    private LocalDateTime createdAt;
    private LocalDateTime matchedAt;
    private String message;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PassengerInfo {
        private Long passengerId;
        private String name;
        private Double pickupLat;
        private Double pickupLng;
        private Double dropLat;
        private Double dropLng;
    }
}
