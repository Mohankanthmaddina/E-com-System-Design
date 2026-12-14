package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.model.Address;
import com.example.buildpro.model.User;
import com.example.buildpro.service.AddressService;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.IndianLocationService;
import com.example.buildpro.service.UserService;
import com.example.buildpro.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AddressController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
@WithMockUser(username = "1", roles = "USER")
class AddressControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AddressService addressService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private IndianLocationService locationService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private User testUser;
    private Address testAddress;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setName("Alice");
        testUser.setEmail("alice@gmail.com");
        testUser.setRole(User.Role.USER);

        testAddress = new Address();
        testAddress.setId(10L);
        testAddress.setUser(testUser);
        testAddress.setName("Alice Home");
        testAddress.setPhone("9876543210");
        testAddress.setAddressLine1("123 Main St");
        testAddress.setCity("Hyderabad");
        testAddress.setState("Telangana");
        testAddress.setPostalCode("500001");
        testAddress.setCountry("India");
        testAddress.setIsDefault(true);
    }

    @Test
    void getUserAddresses_WhenUserExists_ReturnsList() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(addressService.getUserAddresses(testUser)).thenReturn(List.of(testAddress));

        mockMvc.perform(get("/addresses/user/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].city").value("Hyderabad"));
    }

    @Test
    void getUserAddresses_WhenUserNotFound_ReturnsNotFound() throws Exception {
        when(userService.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/addresses/user/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createAddress_WhenUserExists_ReturnsSavedAddress() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(addressService.createAddress(eq(testUser), any(Address.class))).thenReturn(testAddress);

        mockMvc.perform(post("/addresses/user/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(testAddress)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.name").value("Alice Home"));
    }

    @Test
    void updateAddress_WhenFound_ReturnsUpdatedAddress() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(addressService.updateAddress(eq(10L), eq(testUser), any(Address.class))).thenReturn(testAddress);

        mockMvc.perform(put("/addresses/10/user/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(testAddress)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    void updateAddress_WhenAddressNotFound_ReturnsNotFound() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(addressService.updateAddress(eq(99L), eq(testUser), any(Address.class))).thenReturn(null);

        mockMvc.perform(put("/addresses/99/user/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(testAddress)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteAddress_WhenDeleted_ReturnsOk() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(addressService.deleteAddress(10L, testUser)).thenReturn(true);

        mockMvc.perform(delete("/addresses/10/user/1"))
                .andExpect(status().isOk());
    }

    @Test
    void deleteAddress_WhenNotFound_ReturnsNotFound() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(addressService.deleteAddress(99L, testUser)).thenReturn(false);

        mockMvc.perform(delete("/addresses/99/user/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getDefaultAddress_WhenExists_ReturnsAddress() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(addressService.getDefaultAddress(testUser)).thenReturn(testAddress);

        mockMvc.perform(get("/addresses/user/1/default"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    void createAddressFromLocation_ValidCoordinates_ReturnsCreatedAddress() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(locationService.isValidCoordinates(17.385, 78.4867)).thenReturn(true);
        when(locationService.getAddressFromCoordinates(17.385, 78.4867)).thenReturn(Map.of(
                "addressLine1", "Banjara Hills",
                "city", "Hyderabad",
                "state", "Telangana",
                "postalCode", "500034",
                "country", "India"
        ));
        when(addressService.createAddress(eq(testUser), any(Address.class))).thenReturn(testAddress);

        mockMvc.perform(post("/addresses/user/1/from-location")
                        .param("latitude", "17.385")
                        .param("longitude", "78.4867")
                        .param("name", "Alice")
                        .param("phone", "9876543210"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.address.id").value(10));
    }

    @Test
    void createAddressFromLocation_InvalidCoordinates_ReturnsBadRequest() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(locationService.isValidCoordinates(999.0, 999.0)).thenReturn(false);

        mockMvc.perform(post("/addresses/user/1/from-location")
                        .param("latitude", "999.0")
                        .param("longitude", "999.0")
                        .param("name", "Alice")
                        .param("phone", "9876543210"))
                .andExpect(status().isBadRequest());
    }
}
