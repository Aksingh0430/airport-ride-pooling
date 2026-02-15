package com.airport.ridepooling.repository;

import com.airport.ridepooling.model.PoolStatus;
import com.airport.ridepooling.model.RidePool;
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
public interface RidePoolRepository extends JpaRepository<RidePool, Long> {
    
    List<RidePool> findByStatus(PoolStatus status);
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM RidePool p WHERE p.id = :id")
    Optional<RidePool> findByIdWithLock(@Param("id") Long id);
    
    @Query("SELECT p FROM RidePool p WHERE p.status IN ('FORMING', 'CONFIRMED') " +
           "AND p.currentSeats < :maxSeats ORDER BY p.createdAt ASC")
    List<RidePool> findAvailablePools(@Param("maxSeats") int maxSeats);
    
    @Query("SELECT COUNT(p) FROM RidePool p WHERE p.status IN ('FORMING', 'CONFIRMED')")
    long countAvailablePools();
    
    @Query("SELECT p FROM RidePool p WHERE p.status = 'FORMING' AND p.createdAt < :timeout")
    List<RidePool> findStaleFormingPools(@Param("timeout") LocalDateTime timeout);
}
