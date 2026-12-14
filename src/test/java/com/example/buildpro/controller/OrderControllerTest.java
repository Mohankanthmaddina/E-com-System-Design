package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.model.Order;
import com.example.buildpro.model.User;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.OrderService;
import com.example.buildpro.service.UserService;
import com.example.buildpro.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
@WithMockUser(username = "1", roles = "USER")
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private User testUser;
    private Order testOrder;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setName("Alice");
        testUser.setEmail("alice@gmail.com");
        testUser.setRole(User.Role.USER);

        testOrder = new Order();
        testOrder.setId(100L);
        testOrder.setUser(testUser);
        testOrder.setTotalAmount(500.0);
        testOrder.setDeliveryCharge(25.0);
        testOrder.setFinalAmount(525.0);
        testOrder.setStatus(Order.OrderStatus.PENDING);
    }

    @Test
    void createOrder_WhenValid_ReturnsOrder() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(orderService.createOrder(testUser, 10L)).thenReturn(testOrder);

        mockMvc.perform(post("/orders")
                        .param("userId", "1")
                        .param("addressId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void createOrder_WhenUserNotFound_ReturnsNotFound() throws Exception {
        when(userService.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/orders")
                        .param("userId", "99")
                        .param("addressId", "10"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createOrder_WhenServiceThrows_ReturnsBadRequest() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(orderService.createOrder(testUser, 10L)).thenThrow(new RuntimeException("Cart is empty"));

        mockMvc.perform(post("/orders")
                        .param("userId", "1")
                        .param("addressId", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Cart is empty"));
    }

    @Test
    void getUserOrders_WhenUserExists_ReturnsOrders() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(orderService.getUserOrders(testUser)).thenReturn(List.of(testOrder));

        mockMvc.perform(get("/orders/user/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(100));
    }

    @Test
    void getOrder_WhenFound_ReturnsOrder() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(orderService.getOrderById(100L, testUser)).thenReturn(Optional.of(testOrder));

        mockMvc.perform(get("/orders/100").param("userId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100));
    }

    @Test
    void getOrder_WhenNotFound_ReturnsNotFound() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(orderService.getOrderById(999L, testUser)).thenReturn(Optional.empty());

        mockMvc.perform(get("/orders/999").param("userId", "1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void cancelOrder_WhenPending_CancelsAndReturnsUpdatedOrder() throws Exception {
        Order cancelled = new Order();
        cancelled.setId(100L);
        cancelled.setStatus(Order.OrderStatus.CANCELLED);

        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(orderService.getOrderById(100L, testUser)).thenReturn(Optional.of(testOrder));
        when(orderService.updateOrderStatus(100L, Order.OrderStatus.CANCELLED)).thenReturn(cancelled);

        mockMvc.perform(put("/orders/100/cancel").param("userId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void cancelOrder_WhenDelivered_ReturnsBadRequest() throws Exception {
        testOrder.setStatus(Order.OrderStatus.DELIVERED);
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(orderService.getOrderById(100L, testUser)).thenReturn(Optional.of(testOrder));

        mockMvc.perform(put("/orders/100/cancel").param("userId", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Order cannot be cancelled in its current status."));
    }
}
