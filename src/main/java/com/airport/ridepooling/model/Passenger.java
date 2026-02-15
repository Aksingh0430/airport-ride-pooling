package com.airport.ridepooling.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "passengers", indexes = {
    @Index(name = "idx_passenger_status", columnList = "status"),
    @Index(name = "idx_passenger_created", columnList = "created_at")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Passenger {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String name;
    
    @Column(nullable = false)
    private String phoneNumber;
    
    @Column(nullable = false)
    private Double pickupLatitude;
    
    @Column(nullable = false)
    private Double pickupLongitude;
    
    @Column(nullable = false)
    private Double dropLatitude;
    
    @Column(nullable = false)
    private Double dropLongitude;
    
    @Column(nullable = false)
    private Integer luggageCount;
    
    @Column(nullable = false)
    private Integer seatCount;
    
    @Column(nullable = false)
    private Double detourTolerancePercent;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PassengerStatus status;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pool_id")
    private RidePool pool;
    
    @Column(nullable = false)
    private LocalDateTime createdAt;
    
    @Column
    private LocalDateTime matchedAt;
    
    @Column
    private LocalDateTime cancelledAt;
    
    @Version
    private Long version;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (status == null) {
            status = PassengerStatus.WAITING;
        }
    }
}
