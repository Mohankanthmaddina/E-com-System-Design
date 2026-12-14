package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.model.Cart;
import com.example.buildpro.model.CartItem;
import com.example.buildpro.model.Order;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.service.AddressService;
import com.example.buildpro.service.CartService;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.PaymentService;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw",
        "razorpay.key.id=rzp_test_key",
        "razorpay.key.secret=rzp_test_secret"
})
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private CartService cartService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private AddressService addressService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private User testUser;
    private Cart testCart;
    private Order testOrder;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setEmail("alice@gmail.com");
        testUser.setName("Alice");
        testUser.setRole(User.Role.USER);

        Product product = new Product();
        product.setId(5L);
        product.setName("Cement");
        product.setPrice(500.0);

        CartItem item = new CartItem();
        item.setId(1L);
        item.setProduct(product);
        item.setQuantity(2);

        testCart = new Cart();
        testCart.setId(10L);
        testCart.setUser(testUser);
        testCart.setCartItems(List.of(item));

        testOrder = new Order();
        testOrder.setId(100L);
        testOrder.setOrderNumber("ORD_100");
        testOrder.setTotalAmount(1000.0);
        testOrder.setDeliveryCharge(50.0);
        testOrder.setFinalAmount(1050.0);
    }

    @Test
    void createRazorpayOrder_WhenUserNotFound_ReturnsBadRequest() throws Exception {
        when(userService.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/payment/create-razorpay-order").param("userId", "99"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("User not found"));
    }

    @Test
    void createRazorpayOrder_WhenCartEmpty_ReturnsBadRequest() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartService.getCartByUser(testUser)).thenReturn(new Cart());

        mockMvc.perform(post("/payment/create-razorpay-order").param("userId", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Cart is empty"));
    }

    @Test
    void processPayment_Cod_CreatesOrderAndClearsCart() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartService.getCartByUser(testUser)).thenReturn(testCart);
        when(paymentService.processPayment(eq(1L), eq(10L), eq("cod"), anyString())).thenReturn(testOrder);

        mockMvc.perform(post("/payment/process")
                        .param("userId", "1")
                        .param("addressId", "10")
                        .param("paymentMethod", "cod"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.orderId").value(100))
                .andExpect(jsonPath("$.paymentMethod").value("Cash on Delivery"));

        verify(cartService).clearCart(testUser);
    }

    @Test
    void processPayment_OnlineValidSignature_CreatesOrder() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartService.getCartByUser(testUser)).thenReturn(testCart);
        when(paymentService.verifyRazorpaySignature("order_1", "pay_1", "sig_1", "rzp_test_secret"))
                .thenReturn(true);
        when(paymentService.processPayment(1L, 10L, "online", "pay_1")).thenReturn(testOrder);

        mockMvc.perform(post("/payment/process")
                        .param("userId", "1")
                        .param("addressId", "10")
                        .param("paymentMethod", "online")
                        .param("razorpayPaymentId", "pay_1")
                        .param("razorpayOrderId", "order_1")
                        .param("razorpaySignature", "sig_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.paymentMethod").value("Online Payment"));

        verify(cartService).clearCart(testUser);
    }

    @Test
    void processPayment_OnlineInvalidSignature_ReturnsBadRequest() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartService.getCartByUser(testUser)).thenReturn(testCart);
        when(paymentService.verifyRazorpaySignature("order_1", "pay_1", "bad_sig", "rzp_test_secret"))
                .thenReturn(false);

        mockMvc.perform(post("/payment/process")
                        .param("userId", "1")
                        .param("addressId", "10")
                        .param("paymentMethod", "online")
                        .param("razorpayPaymentId", "pay_1")
                        .param("razorpayOrderId", "order_1")
                        .param("razorpaySignature", "bad_sig"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Payment signature verification failed"));
    }

    @Test
    void processPayment_UnsupportedMethod_ReturnsBadRequest() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartService.getCartByUser(testUser)).thenReturn(testCart);

        mockMvc.perform(post("/payment/process")
                        .param("userId", "1")
                        .param("addressId", "10")
                        .param("paymentMethod", "crypto"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unsupported payment method"));
    }

    @Test
    void paymentCancel_RedirectsToCartView() throws Exception {
        mockMvc.perform(get("/payment/cancel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart/view"));
    }
}
