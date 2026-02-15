package com.airport.ridepooling.service;

import com.airport.ridepooling.dto.RideRequest;
import com.airport.ridepooling.dto.RideResponse;
import com.airport.ridepooling.model.PassengerStatus;
import com.airport.ridepooling.repository.PassengerRepository;
import com.airport.ridepooling.repository.RidePoolRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class RidePoolingServiceTest {
    
    @Autowired
    private RidePoolingService ridePoolingService;
    
    @Autowired
    private PassengerRepository passengerRepository;
    
    @Autowired
    private RidePoolRepository poolRepository;
    
    @Test
    void testRequestRide_CreateNewPool() {
        RideRequest request = RideRequest.builder()
                .name("John Doe")
                .phoneNumber("1234567890")
                .pickupLatitude(28.5355)
                .pickupLongitude(77.3910)
                .dropLatitude(28.6139)
                .dropLongitude(77.2090)
                .luggageCount(2)
                .seatCount(1)
                .detourTolerancePercent(30.0)
                .build();
        
        RideResponse response = ridePoolingService.requestRide(request);
        
        assertNotNull(response);
        assertNotNull(response.getPassengerId());
        assertNotNull(response.getPoolId());
        assertEquals("MATCHED", response.getStatus());
        assertEquals(1, response.getPoolSize());
        assertNotNull(response.getEstimatedPrice());
    }
    
    @Test
    void testRequestRide_MatchWithExistingPool() {
        // First passenger
        RideRequest request1 = RideRequest.builder()
                .name("Alice")
                .phoneNumber("1111111111")
                .pickupLatitude(28.5355)
                .pickupLongitude(77.3910)
                .dropLatitude(28.6139)
                .dropLongitude(77.2090)
                .luggageCount(1)
                .seatCount(1)
                .detourTolerancePercent(30.0)
                .build();
        
        RideResponse response1 = ridePoolingService.requestRide(request1);
        
        // Second passenger (similar route)
        RideRequest request2 = RideRequest.builder()
                .name("Bob")
                .phoneNumber("2222222222")
                .pickupLatitude(28.5400)
                .pickupLongitude(77.3950)
                .dropLatitude(28.6100)
                .dropLongitude(77.2100)
                .luggageCount(1)
                .seatCount(1)
                .detourTolerancePercent(30.0)
                .build();
        
        RideResponse response2 = ridePoolingService.requestRide(request2);
        
        assertNotNull(response2);
        assertEquals("MATCHED", response2.getStatus());
        // Should match with existing pool
        assertEquals(response1.getPoolId(), response2.getPoolId());
        assertEquals(2, response2.getPoolSize());
    }
    
    @Test
    void testCancelRide() {
        RideRequest request = RideRequest.builder()
                .name("Charlie")
                .phoneNumber("3333333333")
                .pickupLatitude(28.5355)
                .pickupLongitude(77.3910)
                .dropLatitude(28.6139)
                .dropLongitude(77.2090)
                .luggageCount(2)
                .seatCount(1)
                .detourTolerancePercent(30.0)
                .build();
        
        RideResponse response = ridePoolingService.requestRide(request);
        Long passengerId = response.getPassengerId();
        
        RideResponse cancelResponse = ridePoolingService.cancelRide(passengerId);
        
        assertNotNull(cancelResponse);
        assertEquals("CANCELLED", cancelResponse.getStatus());
        
        // Verify in database
        var passenger = passengerRepository.findById(passengerId).orElseThrow();
        assertEquals(PassengerStatus.CANCELLED, passenger.getStatus());
    }
    
    @Test
    void testGetRideStatus() {
        RideRequest request = RideRequest.builder()
                .name("David")
                .phoneNumber("4444444444")
                .pickupLatitude(28.5355)
                .pickupLongitude(77.3910)
                .dropLatitude(28.6139)
                .dropLongitude(77.2090)
                .luggageCount(1)
                .seatCount(1)
                .detourTolerancePercent(30.0)
                .build();
        
        RideResponse createResponse = ridePoolingService.requestRide(request);
        Long passengerId = createResponse.getPassengerId();
        
        RideResponse statusResponse = ridePoolingService.getRideStatus(passengerId);
        
        assertNotNull(statusResponse);
        assertEquals(passengerId, statusResponse.getPassengerId());
        assertEquals("MATCHED", statusResponse.getStatus());
    }
}
