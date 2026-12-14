package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.dto.OrderDTO;
import com.example.buildpro.dto.ProductDTO;
import com.example.buildpro.dto.UserDTO;
import com.example.buildpro.model.Category;
import com.example.buildpro.model.Order;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.service.AdminService;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.ProductService;
import com.example.buildpro.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AdminRestController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
@WithMockUser(username = "99", roles = "ADMIN")
class AdminRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AdminService adminService;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    @WithMockUser(username = "1", roles = "USER")
    void adminEndpoints_WithUserRole_ReturnsForbidden() throws Exception {
        mockMvc.perform(get("/admin/stats"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getDashboardStats_ReturnsStatsMap() throws Exception {
        when(adminService.getDashboardStats()).thenReturn(Map.of("totalUsers", 10, "totalOrders", 25));

        mockMvc.perform(get("/admin/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(10))
                .andExpect(jsonPath("$.totalOrders").value(25));
    }

    @Test
    void getAllProducts_ReturnsProducts() throws Exception {
        Product p = new Product();
        p.setId(1L);
        p.setName("Sand");
        when(productService.getAllProducts()).thenReturn(List.of(p));

        mockMvc.perform(get("/admin/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Sand"));
    }

    @Test
    void addUpdateDeleteProduct_WorkAsExpected() throws Exception {
        ProductDTO dto = new ProductDTO();
        dto.setId(1L);
        dto.setName("Brick");

        when(productService.deleteProduct(1L)).thenReturn(true);
        when(productService.deleteProduct(99L)).thenReturn(false);

        mockMvc.perform(post("/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Product added successfully"));
        verify(productService).saveProduct(any(ProductDTO.class));

        mockMvc.perform(put("/admin/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Product updated successfully"));
        verify(productService).updateProduct(eq(1L), any(ProductDTO.class));

        mockMvc.perform(delete("/admin/products/1")).andExpect(status().isOk());
        mockMvc.perform(delete("/admin/products/99")).andExpect(status().isNotFound());
    }

    @Test
    void categoriesCrud_WorksAsExpected() throws Exception {
        Category cat = new Category();
        cat.setId(1L);
        cat.setName("Paint");

        when(productService.getAllCategories()).thenReturn(List.of(cat));
        when(productService.createCategory(any(Category.class))).thenReturn(cat);
        when(productService.updateCategory(eq(1L), any(Category.class))).thenReturn(cat);
        when(productService.deleteCategory(1L)).thenReturn(true);

        mockMvc.perform(get("/admin/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Paint"));

        mockMvc.perform(post("/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cat)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Category added successfully"));

        mockMvc.perform(put("/admin/categories/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cat)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Category updated successfully"));

        mockMvc.perform(delete("/admin/categories/1")).andExpect(status().isOk());
    }

    @Test
    void ordersManagement_WorksAsExpected() throws Exception {
        OrderDTO dto = new OrderDTO();
        dto.setId(10L);
        dto.setUserName("Alice");

        Order updated = new Order();
        updated.setId(10L);
        updated.setStatus(Order.OrderStatus.SHIPPED);

        when(adminService.getAllOrdersDTO()).thenReturn(List.of(dto));
        when(adminService.updateOrderStatus(10L, Order.OrderStatus.SHIPPED)).thenReturn(updated);
        when(adminService.deleteOrder(10L)).thenReturn(true);

        mockMvc.perform(get("/admin/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10));

        mockMvc.perform(put("/admin/orders/10/status").param("status", "SHIPPED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"));

        mockMvc.perform(delete("/admin/orders/10")).andExpect(status().isOk());
    }

    @Test
    void usersManagement_WorksAsExpected() throws Exception {
        UserDTO userDTO = new UserDTO();
        userDTO.setId(1L);
        userDTO.setEmail("alice@gmail.com");

        User user = new User();
        user.setId(1L);
        user.setIsVerified(true);

        when(adminService.getAllUsersDTO()).thenReturn(List.of(userDTO));
        when(adminService.toggleUserVerification(1L, true)).thenReturn(user);
        when(adminService.deleteUser(1L)).thenReturn(true);

        mockMvc.perform(get("/admin/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("alice@gmail.com"));

        mockMvc.perform(put("/admin/users/1/verification").param("isVerified", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isVerified").value(true));

        mockMvc.perform(delete("/admin/users/1")).andExpect(status().isOk());
    }

    @Test
    void getSalesReport_ValidAndInvalidDates() throws Exception {
        LocalDateTime start = LocalDateTime.parse("2026-01-01T00:00:00");
        LocalDateTime end = LocalDateTime.parse("2026-01-31T23:59:59");
        when(adminService.getSalesReport(start, end)).thenReturn(Map.of("totalRevenue", 5000.0));

        mockMvc.perform(get("/admin/sales-report")
                        .param("startDate", "2026-01-01T00:00:00")
                        .param("endDate", "2026-01-31T23:59:59"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRevenue").value(5000.0));

        mockMvc.perform(get("/admin/sales-report")
                        .param("startDate", "bad-date")
                        .param("endDate", "2026-01-31T23:59:59"))
                .andExpect(status().isBadRequest());
    }
}
