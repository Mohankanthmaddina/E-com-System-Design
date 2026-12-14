package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.model.Order;
import com.example.buildpro.model.OrderItem;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.service.ComplaintService;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.OrderService;
import com.example.buildpro.service.UserService;
import com.example.buildpro.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserProfileRestController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "spring.mail.username=support@megamart.test",
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
class UserProfileRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private ComplaintService complaintService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setName("Alice");
        testUser.setEmail("alice@gmail.com");
        testUser.setRole(User.Role.USER);
        testUser.setIsVerified(true);
    }

    @Test
    void getSupportEmail_ReturnsConfiguredSupportEmail() throws Exception {
        mockMvc.perform(get("/api/profile/support-email"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("support@megamart.test"));
    }

    @Test
    void getProfile_WhenUserExists_ReturnsUserAndOrderCount() throws Exception {
        Order order = new Order();
        order.setId(10L);
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(orderService.getUserOrders(testUser)).thenReturn(List.of(order));

        mockMvc.perform(get("/api/profile").param("userId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(1))
                .andExpect(jsonPath("$.user.name").value("Alice"))
                .andExpect(jsonPath("$.orderCount").value(1));
    }

    @Test
    void getProfile_WhenUserNotFound_ReturnsNotFound() throws Exception {
        when(userService.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/profile").param("userId", "99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateProfile_WhenUserExists_UpdatesNameAndReturnsUser() throws Exception {
        User payload = new User();
        payload.setName("Alice Updated");

        User updated = new User();
        updated.setId(1L);
        updated.setName("Alice Updated");
        updated.setEmail("alice@gmail.com");
        updated.setRole(User.Role.USER);

        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(userService.updateUser(any(User.class))).thenReturn(updated);

        mockMvc.perform(put("/api/profile/update")
                        .param("userId", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Updated"));
    }

    @Test
    void updateProfile_WhenUserNotFound_ReturnsNotFound() throws Exception {
        User payload = new User();
        payload.setName("Alice Updated");
        when(userService.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(put("/api/profile/update")
                        .param("userId", "99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isNotFound());
    }

    @Test
    void submitComplaint_WhenUserAndOrderExist_SubmitsComplaint() throws Exception {
        Product product = new Product();
        product.setId(5L);
        product.setName("Cement");

        OrderItem item = new OrderItem();
        item.setProduct(product);

        Order order = new Order();
        order.setId(10L);
        order.setOrderItems(List.of(item));

        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(orderService.getOrderById(10L, testUser)).thenReturn(Optional.of(order));

        mockMvc.perform(post("/api/profile/orders/10/complaint")
                        .param("userId", "1")
                        .param("productId", "5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "issueType", "DAMAGED",
                                "description", "Bag torn"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Complaint submitted successfully"));

        verify(complaintService).submitComplaint(eq(testUser), eq(order), eq(product), eq("DAMAGED"), eq("Bag torn"));
    }

    @Test
    void submitComplaint_WhenUserNotFound_ReturnsNotFound() throws Exception {
        when(userService.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/profile/orders/10/complaint")
                        .param("userId", "99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("issueType", "OTHER", "description", "Desc"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void submitComplaint_WhenOrderNotFound_ReturnsNotFound() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(orderService.getOrderById(99L, testUser)).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/profile/orders/99/complaint")
                        .param("userId", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("issueType", "OTHER", "description", "Desc"))))
                .andExpect(status().isNotFound());
    }
}
