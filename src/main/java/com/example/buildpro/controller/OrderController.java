package com.example.buildpro.controller;

import com.example.buildpro.model.Order;
import com.example.buildpro.model.User;
import com.example.buildpro.service.OrderService;
import com.example.buildpro.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final OrderService orderService;

    private final UserService userService;

    public OrderController(OrderService orderService, UserService userService) {
        this.orderService = orderService;
        this.userService = userService;
    }

    @PostMapping
    public ResponseEntity<?> createOrder(
            @RequestParam Long userId,
            @RequestParam Long addressId) {

        log.info("message : Order Creation Initiated, Log_Id : {}, user_id : {}, address_id : {}", "Order200", userId, addressId);

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("message : User Not Found, Log_Id : {}, user_id : {}", "Order201", userId);
            return ResponseEntity.notFound().build();
        }

        try {
            Order order = orderService.createOrder(userOpt.get(), addressId);
            log.info("message : Order Created Successfully, Log_Id : {}, order_id : {}, user_id : {}", "Order202", order.getId(), userId);
            return ResponseEntity.ok(order);
        } catch (RuntimeException e) {
            log.error("message : Order Creation Failed, Log_Id : {}, user_id : {}, error : {}", "Order203", userId, e.getMessage(), e);
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Order>> getUserOrders(@PathVariable Long userId) {

        log.info("message : Fetching User Orders, Log_Id : {}, user_id : {}", "Order204", userId);

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("message : User Not Found, Log_Id : {}, user_id : {}", "Order205", userId);
            return ResponseEntity.notFound().build();
        }

        List<Order> orders = orderService.getUserOrders(userOpt.get());

        log.info("message : User Orders Fetched Successfully, Log_Id : {}, user_id : {}, total_orders : {}", "Order206", userId, orders.size());

        return ResponseEntity.ok(orders);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getOrder(
            @PathVariable Long orderId,
            @RequestParam Long userId) {

        log.info("message : Fetching Order Details, Log_Id : {}, order_id : {}, user_id : {}", "Order207", orderId, userId);

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("message : User Not Found, Log_Id : {}, user_id : {}", "Order208", userId);
            return ResponseEntity.notFound().build();
        }

        Optional<Order> orderOpt = orderService.getOrderById(orderId, userOpt.get());

        if (orderOpt.isPresent()) {
            log.info("message : Order Details Fetched Successfully, Log_Id : {}, order_id : {}", "Order209", orderId);
        } else {
            log.warn("message : Order Not Found, Log_Id : {}, order_id : {}, user_id : {}", "Order210", orderId, userId);
        }

        return orderOpt.map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{orderId}/cancel")
    public ResponseEntity<?> cancelOrder(
            @PathVariable Long orderId,
            @RequestParam Long userId) {

        log.info("message : Order Cancellation Initiated, Log_Id : {}, order_id : {}, user_id : {}", "Order211", orderId, userId);

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("message : User Not Found, Log_Id : {}, user_id : {}", "Order212", userId);
            return ResponseEntity.notFound().build();
        }

        Optional<Order> orderOpt = orderService.getOrderById(orderId, userOpt.get());
        if (orderOpt.isEmpty()) {
            log.warn("message : Order Not Found For Cancellation, Log_Id : {}, order_id : {}, user_id : {}", "Order213", orderId, userId);
            return ResponseEntity.notFound().build();
        }

        Order order = orderOpt.get();
        if (order.getStatus() == Order.OrderStatus.DELIVERED || order.getStatus() == Order.OrderStatus.CANCELLED) {
            log.warn("message : Order Cancellation Rejected, Log_Id : {}, order_id : {}, status : {}", "Order214", orderId, order.getStatus());
            return ResponseEntity.badRequest().body("Order cannot be cancelled in its current status.");
        }

        Order updatedOrder = orderService.updateOrderStatus(orderId, Order.OrderStatus.CANCELLED);

        log.info("message : Order Cancelled Successfully, Log_Id : {}, order_id : {}", "Order215", orderId);

        return ResponseEntity.ok(updatedOrder);
    }
}
