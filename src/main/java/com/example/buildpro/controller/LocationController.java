package com.example.buildpro.controller;

import com.example.buildpro.service.IndianLocationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/location")
public class LocationController {

    private final IndianLocationService locationService;

    public LocationController(IndianLocationService locationService) {
        this.locationService = locationService;
    }

    @GetMapping("/address")
    public ResponseEntity<Map<String, String>> getAddressFromCoordinates(
            @RequestParam double latitude,
            @RequestParam double longitude) {

        // Validate coordinates
        if (!locationService.isValidCoordinates(latitude, longitude)) {
            log.warn("Message : {}, Log_id : {}, Validating Cordinates : {}","Invalid Coordinates","Log_id0001","Geo Cordinate Latituda and langitude issue");
            return ResponseEntity.badRequest().build();
        }

        try {
            Map<String, String> addressDetails = locationService.getAddressFromCoordinates(latitude, longitude);
            log.info("Message  : {}, Log_id : {}, Geolocation:{}","Getting the Location API Data","Log_id0002","Location Details Fetching");
            return ResponseEntity.ok(addressDetails);
        } catch (Exception e) {
            log.info("Message  : {}, Log_id : {}, Geolocation:{}","Failed to fetch Location API Data","Log_id0003","Location Details Fetching Failed");
            return ResponseEntity.internalServerError().build();
        }
    }
}
