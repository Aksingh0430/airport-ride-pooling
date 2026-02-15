package com.airport.ridepooling.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ride_pools", indexes = {
    @Index(name = "idx_pool_status", columnList = "status"),
    @Index(name = "idx_pool_created", columnList = "created_at")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RidePool {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @OneToMany(mappedBy = "pool", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @Builder.Default
    private List<Passenger> passengers = new ArrayList<>();
    
    @Column(nullable = false)
    @Builder.Default
    private Integer currentSeats = 0;
    
    @Column(nullable = false)
    @Builder.Default
    private Integer currentLuggage = 0;
    
    @Column(nullable = false)
    private Double totalDistance;
    
    @Column(nullable = false)
    private Double totalDeviation;
    
    @Column(nullable = false)
    private Double basePrice;
    
    @Column(nullable = false)
    private Double finalPrice;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PoolStatus status;
    
    @Column(nullable = false)
    private LocalDateTime createdAt;
    
    @Column
    private LocalDateTime completedAt;
    
    @Version
    private Long version;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (status == null) {
            status = PoolStatus.FORMING;
        }
        if (currentSeats == null) {
            currentSeats = 0;
        }
        if (currentLuggage == null) {
            currentLuggage = 0;
        }
    }
    
    public boolean canAccommodate(int seats, int luggage, int maxSeats, int maxLuggage) {
        return (currentSeats + seats <= maxSeats) && 
               (currentLuggage + luggage <= maxLuggage);
    }
    
    public void addPassenger(Passenger passenger) {
        passengers.add(passenger);
        currentSeats += passenger.getSeatCount();
        currentLuggage += passenger.getLuggageCount();
        passenger.setPool(this);
    }
    
    public void removePassenger(Passenger passenger) {
        passengers.remove(passenger);
        currentSeats -= passenger.getSeatCount();
        currentLuggage -= passenger.getLuggageCount();
        passenger.setPool(null);
    }
}
