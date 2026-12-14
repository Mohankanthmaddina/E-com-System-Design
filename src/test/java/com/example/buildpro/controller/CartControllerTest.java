package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.model.Cart;
import com.example.buildpro.model.CartItem;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.service.CartService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CartController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
class CartControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CartService cartService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private User testUser;
    private Cart testCart;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setName("Alice");
        testUser.setEmail("alice@gmail.com");
        testUser.setRole(User.Role.USER);

        Product product = new Product();
        product.setId(5L);
        product.setName("Steel Rod");
        product.setPrice(250.0);
        product.setImageUrl("/img/steel.png");

        CartItem item = new CartItem();
        item.setId(20L);
        item.setProduct(product);
        item.setQuantity(2);

        testCart = new Cart();
        testCart.setId(10L);
        testCart.setUser(testUser);
        testCart.setCartItems(List.of(item));
    }

    @Test
    void getCart_WhenUserHasItems_ReturnsCartDTO() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartService.getOrCreateCart(testUser)).thenReturn(testCart);

        mockMvc.perform(get("/cart").param("userId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartId").value(10))
                .andExpect(jsonPath("$.items[0].productId").value(5))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].subtotal").value(500.0));
    }

    @Test
    void getCart_WhenUserNotFound_ReturnsNotFound() throws Exception {
        when(userService.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/cart").param("userId", "99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void addToCart_WhenUserExists_ReturnsUpdatedCart() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartService.addToCart(testUser, 5L, 2)).thenReturn(testCart);

        mockMvc.perform(post("/cart/add")
                        .param("userId", "1")
                        .param("productId", "5")
                        .param("quantity", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    void updateCartItem_WhenUserExists_ReturnsUpdatedCart() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartService.updateCartItemQuantity(testUser, 20L, 4)).thenReturn(testCart);

        mockMvc.perform(put("/cart/update")
                        .param("userId", "1")
                        .param("itemId", "20")
                        .param("quantity", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    void removeFromCart_WhenUserExists_ReturnsUpdatedCart() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartService.removeFromCart(testUser, 20L)).thenReturn(testCart);

        mockMvc.perform(delete("/cart/remove")
                        .param("userId", "1")
                        .param("itemId", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    void clearCart_WhenUserExists_ReturnsClearedCart() throws Exception {
        Cart emptyCart = new Cart();
        emptyCart.setId(10L);
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartService.clearCart(testUser)).thenReturn(emptyCart);

        mockMvc.perform(delete("/cart/clear").param("userId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10));
    }
}
