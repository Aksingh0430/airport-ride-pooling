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
public class PoolResponse {
    
    private Long poolId;
    private String status;
    private Integer passengerCount;
    private Integer totalSeats;
    private Integer totalLuggage;
    private Double totalDistance;
    private Double totalDeviation;
    private Double basePrice;
    private Double finalPrice;
    private List<RideResponse.PassengerInfo> passengers;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}
