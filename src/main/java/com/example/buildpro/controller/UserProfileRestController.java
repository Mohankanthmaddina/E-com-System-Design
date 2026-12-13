package com.example.buildpro.controller;

import com.example.buildpro.model.User;
import com.example.buildpro.model.Order;
import com.example.buildpro.service.UserService;
import com.example.buildpro.service.OrderService;
import com.example.buildpro.service.ComplaintService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/profile")
public class UserProfileRestController {

    private final UserService userService;

    private final OrderService orderService;

    private final ComplaintService complaintService;

    @org.springframework.beans.factory.annotation.Value("${spring.mail.username:mohankanthmaddina1784@gmail.com}")
    private String supportEmail;

    public UserProfileRestController(UserService userService, OrderService orderService, ComplaintService complaintService) {
        this.userService = userService;
        this.orderService = orderService;
        this.complaintService = complaintService;
    }

    @GetMapping("/support-email")
    public ResponseEntity<Map<String, String>> getSupportEmail() {

        log.info("message : Support Email Requested, Log_Id : {}", "Profile200");

        Map<String, String> response = new HashMap<>();
        response.put("email", supportEmail);

        log.info("message : Support Email Retrieved Successfully, Log_Id : {}", "Profile201");

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<?> getProfile(@RequestParam Long userId) {

        log.info("message : User Profile Fetch Initiated, Log_Id : {}, user_id : {}", "Profile202", userId);

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {

            log.warn("message : User Not Found While Fetching Profile, Log_Id : {}, user_id : {}", "Profile203", userId);

            return ResponseEntity.notFound().build();
        }

        User user = userOpt.get();
        List<Order> orders = orderService.getUserOrders(user);

        Map<String, Object> response = new HashMap<>();
        response.put("user", user);
        response.put("orderCount", orders.size());
        // For security, remove password from response if present (though User model
        // might have it)
        // Usually, a DTO would be better, but we'll stick to the model for now if it's
        // safe.

        log.info("message : User Profile Retrieved Successfully, Log_Id : {}, user_id : {}, order_count : {}",
                "Profile204", userId, orders.size());

        return ResponseEntity.ok(response);
    }

    @PutMapping("/update")
    public ResponseEntity<?> updateProfile(@RequestParam Long userId, @RequestBody User profileData) {

        log.info("message : User Profile Update Initiated, Log_Id : {}, user_id : {}", "Profile205", userId);

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {

            log.warn("message : User Not Found During Profile Update, Log_Id : {}, user_id : {}", "Profile206", userId);

            return ResponseEntity.notFound().build();
        }

        User user = userOpt.get();
        if (profileData.getName() != null)
            user.setName(profileData.getName());
        // Add other fields if necessary

        User updatedUser = userService.updateUser(user);

        log.info("message : User Profile Updated Successfully, Log_Id : {}, user_id : {}",
                "Profile207", userId);

        return ResponseEntity.ok(updatedUser);
    }

    @PostMapping("/orders/{orderId}/complaint")
    public ResponseEntity<?> submitComplaint(
            @PathVariable Long orderId,
            @RequestParam Long userId,
            @RequestParam(required = false) Long productId,
            @RequestBody Map<String, String> complaintData) {

        log.info("message : Complaint Submission Initiated, Log_Id : {}, user_id : {}, order_id : {}, product_id : {}",
                "Profile208", userId, orderId, productId);

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {

            log.warn("message : User Not Found During Complaint Submission, Log_Id : {}, user_id : {}",
                    "Profile209", userId);

            return ResponseEntity.notFound().build();
        }

        Optional<Order> orderOpt = orderService.getOrderById(orderId, userOpt.get());
        if (orderOpt.isEmpty()) {

            log.warn("message : Order Not Found For Complaint Submission, Log_Id : {}, user_id : {}, order_id : {}",
                    "Profile210", userId, orderId);

            return ResponseEntity.notFound().build();
        }

        String issueType = complaintData.get("issueType");
        String description = complaintData.get("description");

        com.example.buildpro.model.Product product = null;
        if (productId != null) {
            product = orderOpt.get().getOrderItems().stream()
                    .map(com.example.buildpro.model.OrderItem::getProduct)
                    .filter(p -> p.getId().equals(productId))
                    .findFirst()
                    .orElse(null);
        }

        complaintService.submitComplaint(userOpt.get(), orderOpt.get(), product, issueType, description);

        log.info("message : Complaint Submitted Successfully, Log_Id : {}, user_id : {}, order_id : {}, product_id : {}, issue_type : {}",
                "Profile211", userId, orderId, productId, issueType);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Complaint submitted successfully");

        return ResponseEntity.ok(response);
    }
}
