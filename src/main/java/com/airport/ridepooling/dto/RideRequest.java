package com.airport.ridepooling.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RideRequest {
    
    @NotBlank(message = "Name is required")
    private String name;
    
    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be 10 digits")
    private String phoneNumber;
    
    @NotNull(message = "Pickup latitude is required")
    @DecimalMin(value = "-90.0", message = "Invalid latitude")
    @DecimalMax(value = "90.0", message = "Invalid latitude")
    private Double pickupLatitude;
    
    @NotNull(message = "Pickup longitude is required")
    @DecimalMin(value = "-180.0", message = "Invalid longitude")
    @DecimalMax(value = "180.0", message = "Invalid longitude")
    private Double pickupLongitude;
    
    @NotNull(message = "Drop latitude is required")
    @DecimalMin(value = "-90.0", message = "Invalid latitude")
    @DecimalMax(value = "90.0", message = "Invalid latitude")
    private Double dropLatitude;
    
    @NotNull(message = "Drop longitude is required")
    @DecimalMin(value = "-180.0", message = "Invalid longitude")
    @DecimalMax(value = "180.0", message = "Invalid longitude")
    private Double dropLongitude;
    
    @NotNull(message = "Luggage count is required")
    @Min(value = 0, message = "Luggage count must be at least 0")
    @Max(value = 6, message = "Luggage count cannot exceed 6")
    private Integer luggageCount;
    
    @NotNull(message = "Seat count is required")
    @Min(value = 1, message = "Seat count must be at least 1")
    @Max(value = 4, message = "Seat count cannot exceed 4")
    private Integer seatCount;
    
    @DecimalMin(value = "0.0", message = "Detour tolerance must be at least 0")
    @DecimalMax(value = "100.0", message = "Detour tolerance cannot exceed 100")
    private Double detourTolerancePercent;
}
