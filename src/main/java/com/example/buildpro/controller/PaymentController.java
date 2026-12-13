package com.example.buildpro.controller;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.json.JSONObject;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.example.buildpro.model.Cart;
import com.example.buildpro.model.Order;
import com.example.buildpro.model.User;
import com.example.buildpro.service.CartService;
import com.example.buildpro.service.PaymentService;
import com.example.buildpro.service.UserService;
import com.example.buildpro.service.AddressService;
import com.razorpay.RazorpayClient;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequestMapping("/payment")
public class PaymentController {

    private final PaymentService paymentService;

    private final CartService cartService;

    private final UserService userService;

    private final AddressService addressService;

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    public PaymentController(PaymentService paymentService, CartService cartService, UserService userService, AddressService addressService) {
        this.paymentService = paymentService;
        this.cartService = cartService;
        this.userService = userService;
        this.addressService = addressService;
    }

    @GetMapping("/checkout")
    public String checkoutPage(Model model, @RequestParam Long userId, @RequestParam(required = false) Long addressId) {

        log.info("message : Payment Checkout Initiated, Log_Id : {}, user_id : {}, address_id : {}", "Payment200", userId, addressId);

        Optional<User> userOpt = userService.findById(userId);

        if (userOpt.isEmpty()) {
            log.warn("message : User Not Found For Checkout, Log_Id : {}, user_id : {}", "Payment201", userId);
            return "redirect:/login";
        }

        User user = userOpt.get();
        Cart cart = cartService.getCartByUser(user);

        if (cart == null || cart.getCartItems().isEmpty()) {
            log.warn("message : Cart Is Empty During Checkout, Log_Id : {}, user_id : {}", "Payment202", userId);
            return "redirect:/cart/view?userId=" + user.getId();
        }

        // Get selected address
        com.example.buildpro.model.Address selectedAddress = null;
        if (addressId != null) {
            selectedAddress = addressService.getUserAddresses(user).stream()
                    .filter(addr -> addr.getId().equals(addressId))
                    .findFirst()
                    .orElse(null);
        }

        // Calculate totals
        double subtotal = cart.getCartItems().stream()
                .mapToDouble(item -> item.getQuantity() * item.getProduct().getPrice())
                .sum();

        double deliveryCharge = subtotal * 0.05;
        double discount = subtotal > 1000 ? deliveryCharge * 0.15 : 0;
        double total = subtotal + deliveryCharge - discount;

        model.addAttribute("cart", cart);
        model.addAttribute("selectedAddress", selectedAddress);
        model.addAttribute("subtotal", subtotal);
        model.addAttribute("deliveryCharge", deliveryCharge);
        model.addAttribute("discount", discount);
        model.addAttribute("total", total);
        model.addAttribute("userId", user.getId());
        model.addAttribute("addressId", addressId);

        log.info("message : Payment Checkout Loaded Successfully, Log_Id : {}, user_id : {}, subtotal : {}, delivery_charge : {}, discount : {}, total : {}", "Payment203", userId, subtotal, deliveryCharge, discount, total);

        return "payment";
    }

    // Directly place an order (no payment/verification), then redirect to success
    @GetMapping("/direct-place")
    public String placeOrderDirectly(@RequestParam Long userId, @RequestParam Long addressId) {

        log.info("message : Direct Order Placement Initiated, Log_Id : {}, user_id : {}, address_id : {}", "Payment204", userId, addressId);

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("message : User Not Found For Direct Order, Log_Id : {}, user_id : {}", "Payment205", userId);
            return "redirect:/login?error=User not found";
        }

        User user = userOpt.get();
        Cart cart = cartService.getCartByUser(user);
        if (cart == null || cart.getCartItems().isEmpty()) {
            log.warn("message : Cart Is Empty For Direct Order, Log_Id : {}, user_id : {}", "Payment206", userId);
            return "redirect:/cart/view?userId=" + user.getId() + "&error=Your cart is empty";
        }

        Order order = paymentService.processPayment(userId, addressId, "cod", "COD_" + System.currentTimeMillis());

        log.info("message : Direct Order Created Successfully, Log_Id : {}, order_id : {}, user_id : {}", "Payment207", order.getId(), userId);

        cartService.clearCart(user);

        log.info("message : Cart Cleared After Direct Order, Log_Id : {}, user_id : {}", "Payment208", userId);

        return "redirect:/payment/success?orderId=" + order.getId();
    }

    @PostMapping("/create-razorpay-order")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> createRazorpayOrder(@RequestParam Long userId) {

        log.info("message : Razorpay Order Creation Initiated, Log_Id : {}, user_id : {}", "Payment209", userId);

        try {
            Optional<User> userOpt = userService.findById(userId);
            if (userOpt.isEmpty()) {
                log.warn("message : User Not Found For Razorpay Order, Log_Id : {}, user_id : {}", "Payment210", userId);

                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "User not found");
                return ResponseEntity.badRequest().body(response);
            }

            User user = userOpt.get();
            Cart cart = cartService.getCartByUser(user);
            if (cart == null || cart.getCartItems().isEmpty()) {
                log.warn("message : Cart Is Empty For Razorpay Order, Log_Id : {}, user_id : {}", "Payment211", userId);

                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "Cart is empty");
                return ResponseEntity.badRequest().body(response);
            }

            double totalAmount = cart.getCartItems().stream()
                    .mapToDouble(item -> item.getQuantity() * item.getProduct().getPrice())
                    .sum();
            double deliveryCharge = totalAmount * 0.05;
            double discount = totalAmount > 1000 ? deliveryCharge * 0.15 : 0;
            double finalAmount = totalAmount + deliveryCharge - discount;

            log.info("message : Razorpay Amount Calculated, Log_Id : {}, user_id : {}, subtotal : {}, delivery_charge : {}, discount : {}, final_amount : {}", "Payment212", userId, totalAmount, deliveryCharge, discount, finalAmount);

            RazorpayClient razorpay = new RazorpayClient(razorpayKeyId, razorpayKeySecret);

            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", (int) Math.round(finalAmount * 100)); // amount in paise
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", "txn_" + System.currentTimeMillis());

            com.razorpay.Order razorpayOrder = razorpay.orders.create(orderRequest);

            log.info("message : Razorpay Order Created Successfully, Log_Id : {}, razorpay_order_id : {}, user_id : {}", "Payment213", razorpayOrder.get("id"), userId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("razorpayOrderId", razorpayOrder.get("id"));
            response.put("amount", finalAmount);
            response.put("keyId", razorpayKeyId);
            response.put("currency", "INR");

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("message : Razorpay Order Creation Failed, Log_Id : {}, user_id : {}, error : {}", "Payment214", userId, e.getMessage(), e);

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "Failed to create Razorpay order: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    @PostMapping("/process")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> processPayment(
            @RequestParam Long userId,
            @RequestParam Long addressId,
            @RequestParam String paymentMethod,
            @RequestParam(required = false) String razorpayPaymentId,
            @RequestParam(required = false) String razorpayOrderId,
            @RequestParam(required = false) String razorpaySignature) {

        log.info("message : Payment Processing Initiated, Log_Id : {}, user_id : {}, address_id : {}, payment_method : {}", "Payment215", userId, addressId, paymentMethod);

        try {
            // Get user details
            Optional<User> userOpt = userService.findById(userId);
            if (userOpt.isEmpty()) {
                log.warn("message : User Not Found During Payment Processing, Log_Id : {}, user_id : {}", "Payment216", userId);

                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "User not found");
                return ResponseEntity.badRequest().body(response);
            }

            User user = userOpt.get();

            // Get cart to calculate amount
            Cart cart = cartService.getCartByUser(user);
            if (cart == null || cart.getCartItems().isEmpty()) {
                log.warn("message : Cart Is Empty During Payment Processing, Log_Id : {}, user_id : {}", "Payment217", userId);

                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "Cart is empty");
                return ResponseEntity.badRequest().body(response);
            }

            // Calculate total amount
            double totalAmount = cart.getCartItems().stream()
                    .mapToDouble(item -> item.getQuantity() * item.getProduct().getPrice())
                    .sum();

            double deliveryCharge = totalAmount * 0.05;
            double discount = totalAmount > 1000 ? deliveryCharge * 0.15 : 0;
            double finalAmount = totalAmount + deliveryCharge - discount;

            log.info("message : Payment Amount Calculated, Log_Id : {}, user_id : {}, subtotal : {}, delivery_charge : {}, discount : {}, final_amount : {}", "Payment218", userId, totalAmount, deliveryCharge, discount, finalAmount);

            // Generate order ID
            String orderId = "ORD_" + System.currentTimeMillis();

            Map<String, Object> response = new HashMap<>();

            // Support Cash on Delivery and Online Payment
            if ("cod".equalsIgnoreCase(paymentMethod)) {
                // Cash on Delivery
                log.info("message : Cash On Delivery Processing Started, Log_Id : {}, user_id : {}", "Payment219", userId);

                Order order = paymentService.processPayment(userId, addressId, paymentMethod, "COD_" + orderId);

                log.info("message : Cash On Delivery Order Created Successfully, Log_Id : {}, order_id : {}, order_number : {}", "Payment220", order.getId(), order.getOrderNumber());

                // Clear the cart after successful order
                cartService.clearCart(user);

                log.info("message : Cart Cleared After COD Order, Log_Id : {}, user_id : {}", "Payment221", userId);

                response.put("success", true);
                response.put("orderId", order.getId());
                response.put("orderNumber", order.getOrderNumber());
                response.put("paymentMethod", "Cash on Delivery");
                response.put("redirectUrl", "/user/dashboard?userId=" + userId + "&orderId=" + order.getId()
                        + "&success=Order placed successfully!");
                response.put("message", "Order placed successfully! You will pay on delivery.");

                return ResponseEntity.ok(response);
            } else if ("online".equalsIgnoreCase(paymentMethod)) {

                log.info("message : Online Payment Processing Started, Log_Id : {}, user_id : {}, razorpay_order_id : {}", "Payment222", userId, razorpayOrderId);

                if (razorpayPaymentId == null || razorpayOrderId == null || razorpaySignature == null) {
                    log.warn("message : Missing Razorpay Payment Details, Log_Id : {}, user_id : {}", "Payment223", userId);

                    response.put("success", false);
                    response.put("message", "Missing Razorpay payment details");
                    return ResponseEntity.badRequest().body(response);
                }

                boolean isValid = paymentService.verifyRazorpaySignature(razorpayOrderId, razorpayPaymentId,
                        razorpaySignature, razorpayKeySecret);
                if (!isValid) {
                    log.warn("message : Razorpay Signature Verification Failed, Log_Id : {}, user_id : {}, razorpay_order_id : {}", "Payment224", userId, razorpayOrderId);

                    response.put("success", false);
                    response.put("message", "Payment signature verification failed");
                    return ResponseEntity.badRequest().body(response);
                }

                log.info("message : Razorpay Signature Verified Successfully, Log_Id : {}, user_id : {}", "Payment225", userId);

                Order order = paymentService.processPayment(userId, addressId, "online", razorpayPaymentId);

                log.info("message : Online Payment Order Created Successfully, Log_Id : {}, order_id : {}, order_number : {}", "Payment226", order.getId(), order.getOrderNumber());

                cartService.clearCart(user);

                log.info("message : Cart Cleared After Online Payment, Log_Id : {}, user_id : {}", "Payment227", userId);

                response.put("success", true);
                response.put("orderId", order.getId());
                response.put("orderNumber", order.getOrderNumber());
                response.put("paymentMethod", "Online Payment");
                response.put("redirectUrl", "/user/dashboard?userId=" + userId + "&orderId=" + order.getId()
                        + "&success=Payment successful!");
                response.put("message", "Payment successful! Order placed.");

                return ResponseEntity.ok(response);
            } else {
                log.warn("message : Unsupported Payment Method, Log_Id : {}, user_id : {}, payment_method : {}", "Payment228", userId, paymentMethod);

                response.put("success", false);
                response.put("message", "Unsupported payment method");
                return ResponseEntity.badRequest().body(response);
            }

        } catch (Exception e) {
            log.error("message : Payment Processing Failed, Log_Id : {}, user_id : {}, payment_method : {}, error : {}", "Payment229", userId, paymentMethod, e.getMessage(), e);

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "Payment failed: " + e.getMessage());

            return ResponseEntity.badRequest().body(response);
        }
    }

    @GetMapping("/success")
    public String paymentSuccess(@RequestParam Long orderId, Model model) {

        log.info("message : Payment Success Page Requested, Log_Id : {}, order_id : {}", "Payment230", orderId);


        try {
            Order order = paymentService.getOrderById(orderId);

            log.info("message : Order Retrieved For Payment Success Page, Log_Id : {}, order_id : {}, order_number : {}", "Payment231", orderId, order.getOrderNumber());

            // Calculate order totals for display
            double subtotal = order.getTotalAmount();
            double deliveryCharge = order.getDeliveryCharge();
            double discount = order.getDiscountAmount() != null ? order.getDiscountAmount() : 0;
            double finalAmount = order.getFinalAmount();

            model.addAttribute("order", order);
            model.addAttribute("subtotal", subtotal);
            model.addAttribute("deliveryCharge", deliveryCharge);
            model.addAttribute("discount", discount);
            model.addAttribute("finalAmount", finalAmount);
            model.addAttribute("orderNumber", order.getOrderNumber());
            model.addAttribute("paymentMethod", order.getPaymentMethod());
            model.addAttribute("orderDate", order.getOrderDate());

            log.info("message : Payment Success Page Loaded Successfully, Log_Id : {}, order_id : {}, order_number : {}, final_amount : {}", "Payment232", orderId, order.getOrderNumber(), finalAmount);


            return "payment-success";
        } catch (Exception e) {
            log.error("message : Payment Success Page Loading Failed, Log_Id : {}, order_id : {}, error : {}", "Payment233", orderId, e.getMessage(), e);


            model.addAttribute("error", "Order not found: " + e.getMessage());
            return "payment-error";
        }
    }

    @GetMapping("/cancel")
    public String paymentCancel() {

        log.info("message : Payment Cancelled By User, Log_Id : {}", "Payment234");

        return "redirect:/cart/view";
    }

}
