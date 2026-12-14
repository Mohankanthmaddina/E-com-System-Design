package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.dto.OrderDTO;
import com.example.buildpro.dto.OrderItemDTO;
import com.example.buildpro.model.Order;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.repository.OrderItemRepository;
import com.example.buildpro.repository.OrderRepository;
import com.example.buildpro.repository.ProductRepository;
import com.example.buildpro.service.AdminService;
import com.example.buildpro.service.CustomUserDetailsService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DebugController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
@WithMockUser(username = "1", roles = "USER")
class DebugControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderRepository orderRepository;

    @MockitoBean
    private OrderItemRepository orderItemRepository;

    @MockitoBean
    private ProductRepository productRepository;

    @MockitoBean
    private AdminService adminService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private Order sampleOrder;
    private OrderDTO sampleOrderDTO;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        user.setName("Alice");
        user.setEmail("alice@gmail.com");

        sampleOrder = new Order();
        sampleOrder.setId(10L);
        sampleOrder.setUser(user);
        sampleOrder.setTotalAmount(500.0);
        sampleOrder.setStatus(Order.OrderStatus.PENDING);

        OrderItemDTO itemDTO = new OrderItemDTO(5L, "Cement", 2, 250.0);
        itemDTO.setId(1L);
        itemDTO.setProductBrand("UltraTech");

        sampleOrderDTO = new OrderDTO();
        sampleOrderDTO.setId(10L);
        sampleOrderDTO.setUserName("Alice");
        sampleOrderDTO.setUserEmail("alice@gmail.com");
        sampleOrderDTO.setTotalAmount(500.0);
        sampleOrderDTO.setStatus(Order.OrderStatus.PENDING);
        sampleOrderDTO.setOrderItems(List.of(itemDTO));
    }

    @Test
    void debugOrders_ReturnsOrderSummary() throws Exception {
        when(orderRepository.findAll()).thenReturn(List.of(sampleOrder));
        when(orderItemRepository.findAll()).thenReturn(List.of());
        when(productRepository.findAll()).thenReturn(List.of(new Product()));

        mockMvc.perform(get("/debug/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOrders").value(1))
                .andExpect(jsonPath("$.totalProducts").value(1));
    }

    @Test
    void debugDatabase_ReturnsEntityCounts() throws Exception {
        when(orderRepository.count()).thenReturn(5L);
        when(orderItemRepository.count()).thenReturn(12L);
        when(productRepository.count()).thenReturn(20L);

        mockMvc.perform(get("/debug/database"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.orderCount").value(5))
                .andExpect(jsonPath("$.orderItemCount").value(12))
                .andExpect(jsonPath("$.productCount").value(20));
    }

    @Test
    void debugAdminService_WhenFoundAndNotFound() throws Exception {
        when(adminService.getOrderDTOById(10L)).thenReturn(sampleOrderDTO);
        when(adminService.getOrderDTOById(99L)).thenReturn(null);

        mockMvc.perform(get("/debug/admin-service/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.orderId").value(10));

        mockMvc.perform(get("/debug/admin-service/99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void debugOrderById_WhenFound_ReturnsDetails() throws Exception {
        when(orderRepository.findById(10L)).thenReturn(Optional.of(sampleOrder));

        mockMvc.perform(get("/debug/orders/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.orderId").value(10));
    }

    @Test
    void debugUserOrders_ReturnsUserOrdersCount() throws Exception {
        when(adminService.getOrdersByUserId(1L)).thenReturn(List.of(sampleOrderDTO));

        mockMvc.perform(get("/debug/user-orders/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.ordersCount").value(1));
    }

    @Test
    void debugOrderDetails_ReturnsOrderDetails() throws Exception {
        when(adminService.getOrderDTOById(10L)).thenReturn(sampleOrderDTO);

        mockMvc.perform(get("/debug/order-details/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.orderItemsCount").value(1));
    }

    @Test
    void createTestOrder_ReturnsSuccessNote() throws Exception {
        mockMvc.perform(post("/debug/create-test-order"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
