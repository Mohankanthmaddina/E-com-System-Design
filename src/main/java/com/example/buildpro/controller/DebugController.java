package com.example.buildpro.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.buildpro.dto.OrderDTO;
import com.example.buildpro.model.Order;
import com.example.buildpro.model.OrderItem;
import com.example.buildpro.model.Product;
import com.example.buildpro.repository.OrderItemRepository;
import com.example.buildpro.repository.OrderRepository;
import com.example.buildpro.repository.ProductRepository;
import com.example.buildpro.service.AdminService;
import lombok.extern.slf4j.Slf4j;


@Slf4j
@RestController
@RequestMapping("/debug")
public class DebugController {

    private final OrderRepository orderRepository;

    private final OrderItemRepository orderItemRepository;

    private final ProductRepository productRepository;

    private final AdminService adminService;

    public DebugController(OrderRepository orderRepository, OrderItemRepository orderItemRepository, ProductRepository productRepository, AdminService adminService) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
        this.adminService = adminService;
    }

    @GetMapping("/orders")
    public ResponseEntity<Map<String, Object>> debugOrders() {
        Map<String, Object> result = new HashMap<>();

        log.info("Message : {}, Log_id : {}", "Starting debug orders API", "DebugOrders0001");

        try {
            // Get all orders
            List<Order> orders = orderRepository.findAll();
            result.put("totalOrders", orders.size());

            log.info("Message : {} | Total_orders : {}, Log_id : {}", "Successfully fetched all orders", orders.size(), "DebugOrders0002");

            // Get all order items
            List<OrderItem> orderItems = orderItemRepository.findAll();
            result.put("totalOrderItems", orderItems.size());

            log.info("Message : {} | Total_order_items : {}, Log_id : {}", "Successfully fetched all order items", orderItems.size(), "DebugOrders0003");

            // Get all products
            List<Product> products = productRepository.findAll();
            result.put("totalProducts", products.size());

            log.info("Message : {} | Total_products : {}, Log_id : {}", "Successfully fetched all products", products.size(), "DebugOrders0004");

            // Check each order for items
            Map<String, Object> orderDetails = new HashMap<>();
            for (Order order : orders) {
                Map<String, Object> orderInfo = new HashMap<>();
                orderInfo.put("id", order.getId());
                orderInfo.put("userName", order.getUser() != null ? order.getUser().getName() : "No User");
                orderInfo.put("orderItemsCount", order.getOrderItems() != null ? order.getOrderItems().size() : 0);
                orderInfo.put("totalAmount", order.getTotalAmount());
                orderInfo.put("status", order.getStatus());

                log.info("Message : {} | Order_id : {} | User_id : {}, Log_id : {}",
                        "Processing order details",
                        order.getId(),
                        order.getUser() != null ? order.getUser().getId() : "NULL",
                        "DebugOrders0005");

                // Check order items
                if (order.getOrderItems() != null && !order.getOrderItems().isEmpty()) {
                    List<Map<String, Object>> itemsInfo = new java.util.ArrayList<>();
                    for (OrderItem item : order.getOrderItems()) {
                        Map<String, Object> itemInfo = new HashMap<>();
                        itemInfo.put("id", item.getId());
                        itemInfo.put("productId", item.getProduct() != null ? item.getProduct().getId() : "NULL");
                        itemInfo.put("productName", item.getProduct() != null ? item.getProduct().getName() : "NULL");
                        itemInfo.put("quantity", item.getQuantity());
                        itemInfo.put("price", item.getPrice());
                        itemInfo.put("subtotal", item.getSubtotal());
                        itemsInfo.add(itemInfo);

                        log.info("Message : {} | Order_id : {} | Order_item_id : {} | Product_id : {} | Quantity : {}, Log_id : {}",
                                "Order item details fetched",
                                order.getId(),
                                item.getId(),
                                item.getProduct() != null ? item.getProduct().getId() : "NULL",
                                item.getQuantity(),
                                "DebugOrders0006");
                    }
                    orderInfo.put("items", itemsInfo);
                } else {
                    log.warn("Message : {} | Order_id : {}, Log_id : {}",
                            "No order items found for order",
                            order.getId(),
                            "DebugOrders0007");

                    orderInfo.put("items", "No items found");
                }

                orderDetails.put("order_" + order.getId(), orderInfo);
            }

            result.put("orders", orderDetails);
            result.put("success", true);

            log.info("Message : {} | Total_orders : {} | Total_order_items : {} | Total_products : {}, Log_id : {}",
                    "Debug orders API completed successfully",
                    orders.size(),
                    orderItems.size(),
                    products.size(),
                    "DebugOrders0008");

        } catch (Exception e) {
            result.put("success", false);
            result.put("error", e.getMessage());

            log.error("Message : {}, Log_id : {}",
                    "Error while fetching debug orders: " + e.getMessage(),
                    "DebugOrders0009",
                    e);
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/database")
    public ResponseEntity<Map<String, Object>> debugDatabase() {
        Map<String, Object> result = new HashMap<>();

        log.info("Message : {}, Log_id : {}", "Starting database connection check", "DebugDatabase0001");

        try {
            // Test database connection
            long orderCount = orderRepository.count();

            log.info("Message : {} | Order_count : {}, Log_id : {}", "Successfully fetched order count", orderCount, "DebugDatabase0002");

            long orderItemCount = orderItemRepository.count();

            log.info("Message : {} | Order_item_count : {}, Log_id : {}", "Successfully fetched order item count", orderItemCount, "DebugDatabase0003");

            long productCount = productRepository.count();

            log.info("Message : {} | Product_count : {}, Log_id : {}", "Successfully fetched product count", productCount, "DebugDatabase0004");

            result.put("success", true);
            result.put("orderCount", orderCount);
            result.put("orderItemCount", orderItemCount);
            result.put("productCount", productCount);
            result.put("message", "Database connection successful");

            log.info("Message : {} | Order_count : {} | Order_item_count : {} | Product_count : {}, Log_id : {}",
                    "Database connection successful",
                    orderCount,
                    orderItemCount,
                    productCount,
                    "DebugDatabase0005");

        } catch (Exception e) {
            result.put("success", false);
            result.put("error", e.getMessage());

            log.error("Message : {}, Log_id : {}",
                    "Error checking database connection: " + e.getMessage(),
                    "DebugDatabase0006",
                    e);

        }

        return ResponseEntity.ok(result);
    }



    @GetMapping("/admin-service/{id}")
    public ResponseEntity<Map<String, Object>> debugAdminService(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();

        log.info("Message : {} | Order_id : {}, Log_id : {}", "Starting AdminService debug API", id, "DebugAdminService0001");

        try {
            //System.out.println("Testing AdminService for order ID: " + id);
            OrderDTO orderDTO = adminService.getOrderDTOById(id);

            if (orderDTO == null) {
                log.warn("Message : {} | Order_id : {}, Log_id : {}", "AdminService returned null for order", id, "DebugAdminService0002");

                result.put("success", false);
                result.put("error", "AdminService returned null for order ID: " + id);
                return ResponseEntity.ok(result);
            }

            log.info("Message : {} | Order_id : {}, Log_id : {}", "Successfully retrieved order DTO from AdminService", id, "DebugAdminService0003");

            result.put("success", true);
            result.put("orderId", orderDTO.getId());
            result.put("userName", orderDTO.getUserName());
            result.put("userEmail", orderDTO.getUserEmail());
            result.put("totalAmount", orderDTO.getTotalAmount());
            result.put("status", orderDTO.getStatus());
            result.put("orderItemsCount", orderDTO.getOrderItems() != null ? orderDTO.getOrderItems().size() : 0);

            log.info("Message : {} | Order_id : {} | Order_items_count : {}, Log_id : {}",
                    "Order DTO details processed successfully",
                    orderDTO.getId(),
                    orderDTO.getOrderItems() != null ? orderDTO.getOrderItems().size() : 0,
                    "DebugAdminService0004");

            if (orderDTO.getOrderItems() != null && !orderDTO.getOrderItems().isEmpty()) {
                List<Map<String, Object>> itemsInfo = new java.util.ArrayList<>();
                for (var item : orderDTO.getOrderItems()) {
                    Map<String, Object> itemInfo = new HashMap<>();
                    itemInfo.put("itemId", item.getId());
                    itemInfo.put("productId", item.getProductId());
                    itemInfo.put("productName", item.getProductName());
                    itemInfo.put("productBrand", item.getProductBrand());
                    itemInfo.put("quantity", item.getQuantity());
                    itemInfo.put("price", item.getPrice());
                    itemInfo.put("subtotal", item.getSubtotal());
                    itemsInfo.add(itemInfo);

                    log.info("Message : {} | Order_id : {} | Order_item_id : {} | Product_id : {}, Log_id : {}",
                            "Order item details processed",
                            id,
                            item.getId(),
                            item.getProductId(),
                            "DebugAdminService0005");
                }
                result.put("orderItems", itemsInfo);
            } else {
                log.warn("Message : {} | Order_id : {}, Log_id : {}",
                        "No order items found in AdminService response",
                        id,
                        "DebugAdminService0006");

                result.put("orderItems", "No items found");
            }

            log.info("Message : {} | Order_id : {}, Log_id : {}",
                    "AdminService debug API completed successfully",
                    id,
                    "DebugAdminService0007");

        } catch (Exception e) {
            result.put("success", false);
            result.put("error", e.getMessage());

            log.error("Message : {} | Order_id : {}, Log_id : {}",
                    "Error while fetching order details from AdminService: " + e.getMessage(),
                    id,
                    "DebugAdminService0008",
                    e);
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/orders/{id}")
    public ResponseEntity<Map<String, Object>> debugOrderById(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();

        try {
            Order order = orderRepository.findById(id).orElse(null);
            if (order == null) {
                result.put("success", false);
                result.put("error", "Order not found with ID: " + id);
                return ResponseEntity.ok(result);
            }

            result.put("orderId", order.getId());
            result.put("userName", order.getUser() != null ? order.getUser().getName() : "No User");
            result.put("userEmail", order.getUser() != null ? order.getUser().getEmail() : "No Email");
            result.put("totalAmount", order.getTotalAmount());
            result.put("status", order.getStatus());
            result.put("orderDate", order.getOrderDate());

            // Check order items
            if (order.getOrderItems() != null && !order.getOrderItems().isEmpty()) {
                result.put("orderItemsCount", order.getOrderItems().size());
                List<Map<String, Object>> itemsInfo = new java.util.ArrayList<>();

                for (OrderItem item : order.getOrderItems()) {
                    Map<String, Object> itemInfo = new HashMap<>();
                    itemInfo.put("itemId", item.getId());
                    itemInfo.put("productId", item.getProduct() != null ? item.getProduct().getId() : "NULL");
                    itemInfo.put("productName", item.getProduct() != null ? item.getProduct().getName() : "NULL");
                    itemInfo.put("productBrand", item.getProduct() != null ? item.getProduct().getBrand() : "NULL");
                    itemInfo.put("quantity", item.getQuantity());
                    itemInfo.put("price", item.getPrice());
                    itemInfo.put("subtotal", item.getSubtotal());
                    itemsInfo.add(itemInfo);
                }
                result.put("orderItems", itemsInfo);
            } else {
                result.put("orderItemsCount", 0);
                result.put("orderItems", "No items found");
            }

            result.put("success", true);

        } catch (Exception e) {
            result.put("success", false);
            result.put("error", e.getMessage());
            //e.printStackTrace();
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/user-orders/{userId}")
    public ResponseEntity<Map<String, Object>> debugUserOrders(@PathVariable Long userId) {
        Map<String, Object> result = new HashMap<>();

        try {
            /*System.out.println("=== DEBUG USER ORDERS ===");
            System.out.println("Fetching orders for user ID: " + userId);*/

            // Test AdminService method
            List<OrderDTO> userOrders = adminService.getOrdersByUserId(userId);

            result.put("success", true);
            result.put("userId", userId);
            result.put("ordersCount", userOrders.size());
            result.put("orders", userOrders);

            System.out.println("✅ Found " + userOrders.size() + " orders for user ID: " + userId);

        } catch (Exception e) {
            result.put("success", false);
            result.put("error", e.getMessage());
            //e.printStackTrace();
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/order-details/{orderId}")
    public ResponseEntity<Map<String, Object>> debugOrderDetails(@PathVariable Long orderId) {
        Map<String, Object> result = new HashMap<>();

        try {
            /*System.out.println("=== DEBUG ORDER DETAILS ===");
            System.out.println("Testing order details for order ID: " + orderId);*/

            // Test AdminService method
            OrderDTO orderDTO = adminService.getOrderDTOById(orderId);

            if (orderDTO == null) {
                result.put("success", false);
                result.put("error", "Order not found with ID: " + orderId);
                return ResponseEntity.ok(result);
            }

            result.put("success", true);
            result.put("orderId", orderDTO.getId());
            result.put("userName", orderDTO.getUserName());
            result.put("userEmail", orderDTO.getUserEmail());
            result.put("totalAmount", orderDTO.getTotalAmount());
            result.put("status", orderDTO.getStatus());
            result.put("orderItemsCount", orderDTO.getOrderItems() != null ? orderDTO.getOrderItems().size() : 0);

            if (orderDTO.getOrderItems() != null && !orderDTO.getOrderItems().isEmpty()) {
                List<Map<String, Object>> itemsInfo = new java.util.ArrayList<>();
                for (var item : orderDTO.getOrderItems()) {
                    Map<String, Object> itemInfo = new HashMap<>();
                    itemInfo.put("itemId", item.getId());
                    itemInfo.put("productId", item.getProductId());
                    itemInfo.put("productName", item.getProductName());
                    itemInfo.put("productBrand", item.getProductBrand());
                    itemInfo.put("quantity", item.getQuantity());
                    itemInfo.put("price", item.getPrice());
                    itemInfo.put("subtotal", item.getSubtotal());
                    itemsInfo.add(itemInfo);
                }
                result.put("orderItems", itemsInfo);
            } else {
                result.put("orderItems", "No items found");
            }

            System.out.println("✅ Order details loaded successfully for order ID: " + orderId);

        } catch (Exception e) {
            result.put("success", false);
            result.put("error", e.getMessage());
            //e.printStackTrace();
        }

        return ResponseEntity.ok(result);
    }

    @PostMapping("/create-test-order")
    public ResponseEntity<Map<String, Object>> createTestOrder() {
        Map<String, Object> result = new HashMap<>();

        try {
            // This is a simple test to create sample data if none exists
            // You would need to implement proper order creation logic
            result.put("success", true);
            result.put("message", "Test order creation endpoint - implement order creation logic here");
            result.put("note", "Check if you have orders in the database first using /debug/orders");

        } catch (Exception e) {
            result.put("success", false);
            result.put("error", e.getMessage());
            //e.printStackTrace();
        }

        return ResponseEntity.ok(result);
    }
}
