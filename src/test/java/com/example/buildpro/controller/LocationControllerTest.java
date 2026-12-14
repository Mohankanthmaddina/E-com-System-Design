package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.IndianLocationService;
import com.example.buildpro.util.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(LocationController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
class LocationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IndianLocationService locationService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void getAddressFromCoordinates_ValidCoordinates_ReturnsAddress() throws Exception {
        when(locationService.isValidCoordinates(17.385, 78.4867)).thenReturn(true);
        when(locationService.getAddressFromCoordinates(17.385, 78.4867)).thenReturn(Map.of(
                "addressLine1", "Hitech City",
                "city", "Hyderabad",
                "state", "Telangana",
                "postalCode", "500081",
                "country", "India"
        ));

        mockMvc.perform(get("/api/location/address")
                        .param("latitude", "17.385")
                        .param("longitude", "78.4867"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value("Hyderabad"))
                .andExpect(jsonPath("$.postalCode").value("500081"));
    }

    @Test
    void getAddressFromCoordinates_InvalidCoordinates_ReturnsBadRequest() throws Exception {
        when(locationService.isValidCoordinates(999.0, 999.0)).thenReturn(false);

        mockMvc.perform(get("/api/location/address")
                        .param("latitude", "999.0")
                        .param("longitude", "999.0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAddressFromCoordinates_ServiceThrows_ReturnsInternalServerError() throws Exception {
        when(locationService.isValidCoordinates(17.385, 78.4867)).thenReturn(true);
        when(locationService.getAddressFromCoordinates(17.385, 78.4867)).thenThrow(new RuntimeException("API down"));

        mockMvc.perform(get("/api/location/address")
                        .param("latitude", "17.385")
                        .param("longitude", "78.4867"))
                .andExpect(status().isInternalServerError());
    }
}
