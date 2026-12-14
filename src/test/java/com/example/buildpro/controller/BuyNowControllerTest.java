package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.model.Address;
import com.example.buildpro.model.Order;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.repository.OrderRepository;
import com.example.buildpro.service.AddressService;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.PaymentService;
import com.example.buildpro.service.ProductService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BuyNowController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw",
        "razorpay.key.id=rzp_test_key",
        "razorpay.key.secret=rzp_test_secret"
})
class BuyNowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private AddressService addressService;

    @MockitoBean
    private OrderRepository orderRepository;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private User testUser;
    private Product testProduct;
    private Address testAddress;
    private Order savedOrder;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setName("Alice");
        testUser.setEmail("alice@gmail.com");
        testUser.setRole(User.Role.USER);

        testProduct = new Product();
        testProduct.setId(5L);
        testProduct.setName("Bricks");
        testProduct.setPrice(500.0);
        testProduct.setStockQuantity(20);

        testAddress = new Address();
        testAddress.setId(10L);
        testAddress.setUser(testUser);
        testAddress.setCity("Hyderabad");

        savedOrder = new Order();
        savedOrder.setId(200L);
        savedOrder.setOrderNumber("ORD_200");
    }

    @Test
    void createRazorpayOrder_InsufficientStock_ReturnsBadRequest() throws Exception {
        testProduct.setStockQuantity(1);
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(productService.getProductById(5L)).thenReturn(Optional.of(testProduct));

        mockMvc.perform(post("/buynow/create-razorpay-order")
                        .param("productId", "5")
                        .param("userId", "1")
                        .param("quantity", "5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Insufficient stock"));
    }

    @Test
    void createRazorpayOrder_UserNotFound_ReturnsBadRequest() throws Exception {
        when(userService.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/buynow/create-razorpay-order")
                        .param("productId", "5")
                        .param("userId", "99")
                        .param("quantity", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("User not found"));
    }

    @Test
    void processOnlinePayment_ValidSignature_CreatesOrderAndUpdatesStock() throws Exception {
        when(paymentService.verifyRazorpaySignature("order_1", "pay_1", "sig_1", "rzp_test_secret"))
                .thenReturn(true);
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(productService.getProductById(5L)).thenReturn(Optional.of(testProduct));
        when(addressService.getUserAddresses(testUser)).thenReturn(List.of(testAddress));
        when(orderRepository.save(any(Order.class))).thenReturn(savedOrder);

        mockMvc.perform(post("/buynow/process-online")
                        .param("productId", "5")
                        .param("userId", "1")
                        .param("addressId", "10")
                        .param("quantity", "2")
                        .param("razorpayPaymentId", "pay_1")
                        .param("razorpayOrderId", "order_1")
                        .param("razorpaySignature", "sig_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.orderId").value(200))
                .andExpect(jsonPath("$.orderNumber").value("ORD_200"));

        verify(productService).updateProduct(eq(5L), any(Product.class));
    }

    @Test
    void processOnlinePayment_InvalidSignature_ReturnsBadRequest() throws Exception {
        when(paymentService.verifyRazorpaySignature("order_1", "pay_1", "bad_sig", "rzp_test_secret"))
                .thenReturn(false);

        mockMvc.perform(post("/buynow/process-online")
                        .param("productId", "5")
                        .param("userId", "1")
                        .param("addressId", "10")
                        .param("quantity", "1")
                        .param("razorpayPaymentId", "pay_1")
                        .param("razorpayOrderId", "order_1")
                        .param("razorpaySignature", "bad_sig"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Payment signature verification failed"));
    }

    @Test
    void processBuyNowCOD_ValidRequest_CreatesCodOrder() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(productService.getProductById(5L)).thenReturn(Optional.of(testProduct));
        when(addressService.getUserAddresses(testUser)).thenReturn(List.of(testAddress));
        when(orderRepository.save(any(Order.class))).thenReturn(savedOrder);

        mockMvc.perform(post("/buynow/process-cod")
                        .param("productId", "5")
                        .param("userId", "1")
                        .param("addressId", "10")
                        .param("quantity", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.orderId").value(200));

        verify(productService).updateProduct(eq(5L), any(Product.class));
    }

    @Test
    void processBuyNowCOD_AddressNotFound_ReturnsBadRequest() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(testUser));
        when(productService.getProductById(5L)).thenReturn(Optional.of(testProduct));
        when(addressService.getUserAddresses(testUser)).thenReturn(List.of());

        mockMvc.perform(post("/buynow/process-cod")
                        .param("productId", "5")
                        .param("userId", "1")
                        .param("addressId", "999")
                        .param("quantity", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Address not found"));
    }
}
