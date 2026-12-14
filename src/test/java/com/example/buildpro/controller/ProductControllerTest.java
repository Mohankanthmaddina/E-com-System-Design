package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.model.Cart;
import com.example.buildpro.model.Category;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.service.CartService;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.ProductService;
import com.example.buildpro.service.UserService;
import com.example.buildpro.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProductController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private CartService cartService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private Category category;
    private Product product;
    private User user;

    @BeforeEach
    void setUp() {
        category = new Category();
        category.setId(1L);
        category.setName("Cement");

        product = new Product();
        product.setId(10L);
        product.setName("UltraTech Cement");
        product.setBrand("UltraTech");
        product.setPrice(400.0);
        product.setStockQuantity(50);
        product.setCategory(category);

        user = new User();
        user.setId(1L);
        user.setEmail("user@gmail.com");
        user.setRole(User.Role.USER);
    }

    @Test
    void getProducts_ReturnsPagedProducts() throws Exception {
        Page<Product> page = new PageImpl<>(List.of(product));
        when(productService.getAllProducts(any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(10))
                .andExpect(jsonPath("$.content[0].name").value("UltraTech Cement"));
    }

    @Test
    void getProductsByCategory_ReturnsMatchingProducts() throws Exception {
        when(productService.getProductsByCategory("Cement")).thenReturn(List.of(product));

        mockMvc.perform(get("/products/category/Cement"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].brand").value("UltraTech"));
    }

    @Test
    void getProductsByBrand_ReturnsMatchingProducts() throws Exception {
        when(productService.getProductsByBrand("UltraTech")).thenReturn(List.of(product));

        mockMvc.perform(get("/products/brand/UltraTech"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("UltraTech Cement"));
    }

    @Test
    void searchProducts_ReturnsProductDTOs() throws Exception {
        when(productService.searchProducts("Cement")).thenReturn(List.of(product));

        mockMvc.perform(get("/products/search").param("q", "Cement"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].categoryName").value("Cement"));
    }

    @Test
    void getAllCategories_ReturnsCategories() throws Exception {
        when(productService.getAllCategories()).thenReturn(List.of(category));

        mockMvc.perform(get("/products/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Cement"));
    }

    @Test
    void addToCart_WhenUserExists_ReturnsSuccess() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(user));
        when(cartService.addToCart(user, 10L, 1)).thenReturn(new Cart());

        mockMvc.perform(post("/products/add/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("userId", 1))))
                .andExpect(status().isOk())
                .andExpect(content().string("Product added to cart successfully"));
    }

    @Test
    void addToCart_WhenUserMissing_ReturnsBadRequest() throws Exception {
        when(userService.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/products/add/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("userId", 99))))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("User not found"));
    }
}
