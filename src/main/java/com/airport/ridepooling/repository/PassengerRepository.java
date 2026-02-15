package com.airport.ridepooling.repository;

import com.airport.ridepooling.model.Passenger;
import com.airport.ridepooling.model.PassengerStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PassengerRepository extends JpaRepository<Passenger, Long> {
    
    List<Passenger> findByStatus(PassengerStatus status);
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Passenger p WHERE p.id = :id")
    Optional<Passenger> findByIdWithLock(@Param("id") Long id);
    
    @Query("SELECT p FROM Passenger p WHERE p.status = :status AND p.createdAt > :since")
    List<Passenger> findByStatusAndCreatedAtAfter(
        @Param("status") PassengerStatus status, 
        @Param("since") LocalDateTime since
    );
    
    @Query("SELECT COUNT(p) FROM Passenger p WHERE p.status = 'WAITING'")
    long countActiveRequests();
    
    @Query("SELECT p FROM Passenger p WHERE p.status = 'WAITING' AND p.createdAt < :timeout")
    List<Passenger> findTimedOutPassengers(@Param("timeout") LocalDateTime timeout);
}
