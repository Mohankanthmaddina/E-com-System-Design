package com.example.buildpro.service;

import com.example.buildpro.model.Order;
import com.example.buildpro.model.User;
import com.example.buildpro.repository.OrderRepository;
import com.example.buildpro.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class PaymentService {

    private final OrderRepository orderRepository;

    private final UserRepository userRepository;

    private final OrderService orderService;

    public PaymentService(OrderRepository orderRepository, UserRepository userRepository, OrderService orderService) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.orderService = orderService;
    }

    @org.springframework.transaction.annotation.Transactional
    public Order processPayment(Long userId, Long addressId, String paymentMethod, String paymentId) {
        log.info("Log_ID: {}, User : {}, message: {}", "PaymentService200", userId, "Payment_Processing_Started_Method_" + paymentMethod);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> {
                    log.warn("Log_ID: {}, User Not Found : {}, message: {}", "PaymentService404", userId, "Suspicious_User");
                    return new RuntimeException("User not found");
                });

        // Use OrderService to create order (Single Source of Truth)
        // This handles stock decrement, cart clearing, and basic calculations
        Order order = orderService.createOrder(user, addressId);

        // Update payment details
        order.setPaymentMethod(paymentMethod);
        order.setPaymentId(paymentId);
        order.setOrderNumber(paymentMethod.equalsIgnoreCase("cod") ? "COD_" + System.currentTimeMillis()
                : "ORD_" + System.currentTimeMillis());

        // Confirm order if payment is successful (or COD)
        order.setStatus(Order.OrderStatus.CONFIRMED);

        Order savedOrder = orderRepository.save(order);
        log.info("Log_ID: {}, Order : {}, message: {}", "PaymentService201", savedOrder.getId(), "Payment_Processed_Successfully_User_" + userId);
        return savedOrder;
    }

    public Order getOrderById(Long orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow(() -> {
            log.warn("Log_ID: {}, Order Not Found : {}, message: {}", "PaymentService404", orderId, "Order_Not_Found");
            return new RuntimeException("Order not found");
        });
        log.info("Log_ID: {}, Order : {}, message: {}", "PaymentService200", orderId, "Order_Retrieved_Successfully");
        return order;
    }

    public boolean verifyRazorpaySignature(String orderId, String paymentId, String signature, String secret) {
        try {
            String payload = orderId + "|" + paymentId;
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(), "HmacSHA256"));
            byte[] hash = mac.doFinal(payload.getBytes());
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1)
                    hexString.append('0');
                hexString.append(hex);
            }
            boolean isValid = hexString.toString().equals(signature);
            if (isValid) {
                log.info("Log_ID: {}, Order : {}, message: {}", "PaymentService200", orderId, "Razorpay_Signature_Verified");
            } else {
                log.warn("Log_ID: {}, Order : {}, message: {}", "PaymentService401", orderId, "Razorpay_Signature_Invalid");
            }
            return isValid;
        } catch (Exception e) {
            log.error("Log_ID: {}, Order : {}, message: {}", "PaymentService500", orderId, "Signature_Verification_Failed_" + e.getMessage(), e);
            return false;
        }
    }
}