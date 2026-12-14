package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.model.Category;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.model.analytics.ProductTrendingAnalytics;
import com.example.buildpro.model.analytics.UserCategoryPreference;
import com.example.buildpro.service.AnalyticsService;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.UserService;
import com.example.buildpro.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AnalyticsRestController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
class AnalyticsRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnalyticsService analyticsService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private User testUser;
    private Category testCategory;
    private Product testProduct;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setEmail("alice@gmail.com");
        testUser.setName("Alice");
        testUser.setRole(User.Role.USER);

        testCategory = new Category();
        testCategory.setId(2L);
        testCategory.setName("Tiles");

        testProduct = new Product();
        testProduct.setId(5L);
        testProduct.setName("Ceramic Tile");
        testProduct.setBrand("Kajaria");
        testProduct.setPrice(80.0);
        testProduct.setCategory(testCategory);
    }

    @Test
    void getPersonalizedProductFeed_ActiveUser_ReturnsPersonalizedFeed() throws Exception {
        UserCategoryPreference pref = UserCategoryPreference.builder()
                .userId(1L)
                .categoryId(2L)
                .categoryName("Tiles")
                .totalQuantity(5L)
                .build();
        ProductTrendingAnalytics trending = ProductTrendingAnalytics.builder()
                .productId(5L)
                .productName("Ceramic Tile")
                .cartCount(12L)
                .rankOrder(1)
                .build();

        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(analyticsService.isNewOrInactiveUser(testUser)).thenReturn(false);
        when(analyticsService.getUserCategoryPreference(testUser)).thenReturn(Optional.of(pref));
        when(analyticsService.getUserProductFeed(testUser)).thenReturn(List.of(testProduct));
        when(analyticsService.getTopTrendingAnalytics()).thenReturn(List.of(trending));

        mockMvc.perform(get("/api/analytics/feed").param("userId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isNewUser").value(false))
                .andExpect(jsonPath("$.feedType").value("PERSONALIZED_PREFERENCE"))
                .andExpect(jsonPath("$.preferredCategory").value("Tiles"))
                .andExpect(jsonPath("$.products[0].id").value(5))
                .andExpect(jsonPath("$.trendingProducts[0].productId").value(5));
    }

    @Test
    void getPersonalizedCategories_ReturnsOrderedCategories() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(analyticsService.getCategoryFeed(testUser)).thenReturn(List.of(testCategory));

        mockMvc.perform(get("/api/analytics/categories").param("userId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Tiles"));
    }

    @Test
    void getUserPreference_GuestUser_ReturnsGuestMessage() throws Exception {
        mockMvc.perform(get("/api/analytics/user-preference"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isLoggedIn").value(false));
    }

    @Test
    void getUserPreference_NewUserWithoutPreference_ReturnsNewUserFlag() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(analyticsService.getUserCategoryPreference(testUser)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/analytics/user-preference").param("userId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isLoggedIn").value(true))
                .andExpect(jsonPath("$.isNewUser").value(true));
    }
}
