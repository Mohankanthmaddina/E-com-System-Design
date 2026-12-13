
package com.example.buildpro.service;

import com.example.buildpro.model.*;
import com.example.buildpro.dto.OrderDTO;
import com.example.buildpro.dto.OrderItemDTO;
import com.example.buildpro.dto.UserDTO;
import com.example.buildpro.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AdminService {

    private final UserRepository userRepository;

    private final ProductRepository productRepository;

    private final OrderRepository orderRepository;

    private final CategoryRepository categoryRepository;

    private final CartRepository cartRepository;

    private final CartItemRepository cartItemRepository;

    private final AddressRepository addressRepository;

    private final OTPRepository otpRepository;

    private final EmailService emailService;

    public AdminService(UserRepository userRepository, ProductRepository productRepository, OrderRepository orderRepository, CategoryRepository categoryRepository, CartRepository cartRepository, CartItemRepository cartItemRepository, AddressRepository addressRepository, OTPRepository otpRepository, EmailService emailService) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.categoryRepository = categoryRepository;
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.addressRepository = addressRepository;
        this.otpRepository = otpRepository;
        this.emailService = emailService;
    }

    public Map<String, Object> getDashboardStats() {
        Map<String, Object> stats = new HashMap<>();

        stats.put("totalUsers", userRepository.count());
        stats.put("totalProducts", productRepository.count());
        stats.put("totalOrders", orderRepository.count());
        stats.put("totalCategories", categoryRepository.count());

        // Calculate total revenue
        Integer totalRevenue = (int) orderRepository.findAll().stream()
                .mapToDouble(Order::getFinalAmount)
                .sum();
        stats.put("totalRevenue", totalRevenue);
        // 1% of sales amount as revenue metric
        stats.put("revenueOnePercent", totalRevenue * 0.01);

        // Recent orders count
        LocalDateTime lastWeek = LocalDateTime.now().minusDays(7);
        Long recentOrders = orderRepository.findAll().stream()
                .filter(order -> order.getOrderDate().isAfter(lastWeek))
                .count();
        stats.put("recentOrders", recentOrders);

        // Recent orders list (top 5)
        List<Map<String, Object>> recentOrdersList = orderRepository.findAll().stream()
                .sorted((a, b) -> {
                    LocalDateTime da = a.getOrderDate();
                    LocalDateTime db = b.getOrderDate();
                    if (da == null && db == null)
                        return 0;
                    if (da == null)
                        return 1;
                    if (db == null)
                        return -1;
                    return db.compareTo(da);
                })
                .limit(5)
                .map(o -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", o.getId());
                    m.put("userName", o.getUser() != null ? o.getUser().getName() : "-");
                    m.put("finalAmount", o.getFinalAmount());
                    m.put("status", o.getStatus() != null ? o.getStatus().toString() : "-");
                    m.put("orderDate", o.getOrderDate());
                    return m;
                })
                .toList();
        stats.put("recentOrdersList", recentOrdersList);

        // Cart item frequency (most and least occurred)
        try {
            // Load all cart items and aggregate by product name
            List<CartItem> allCartItems = cartItemRepository.findAll();
            Map<String, Long> productCounts = allCartItems.stream()
                    .filter(ci -> ci.getProduct() != null)
                    .collect(Collectors.groupingBy(ci -> ci.getProduct().getName(), Collectors.counting()));

            if (!productCounts.isEmpty()) {
                Map.Entry<String, Long> most = productCounts.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .orElse(null);
                Map.Entry<String, Long> least = productCounts.entrySet().stream()
                        .min(Map.Entry.comparingByValue())
                        .orElse(null);

                if (most != null) {
                    stats.put("cartMostProduct", most.getKey());
                    stats.put("cartMostCount", most.getValue());
                }
                if (least != null) {
                    stats.put("cartLeastProduct", least.getKey());
                    stats.put("cartLeastCount", least.getValue());
                }
            }
        } catch (Exception e) {
            log.warn("Log_ID: {}, Error : {}, message: {}", "AdminService500", e.getMessage(), "Cart_Frequency_Stats_Failed");
        }

        log.info("Log_ID: {}, TotalOrders : {}, message: {}", "AdminService200", stats.get("totalOrders"), "Dashboard_Stats_Generated");
        return stats;
    }

    public List<User> getAllUsers() {
        List<User> users = userRepository.findAll();
        log.info("Log_ID: {}, Count : {}, message: {}", "AdminService200", users.size(), "All_Users_Fetched");
        return users;
    }

    public User toggleUserVerification(Long userId, Boolean isVerified) {
        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Log_ID: {}, User Not Found : {}, message: {}", "AdminService404", userId, "Suspicious_User");
            return null;
        }
        User user = userOpt.get();
        user.setIsVerified(isVerified != null ? isVerified : false);
        User saved = userRepository.save(user);
        log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "User_Verification_Toggled_To_" + saved.getIsVerified());
        return saved;
    }

    public boolean deleteUser(Long userId) {
        try {
            // Get the user once to avoid multiple database calls
            Optional<User> userOpt = userRepository.findById(userId);
            if (!userOpt.isPresent()) {
                log.warn("Log_ID: {}, User Not Found : {}, message: {}", "AdminService404", userId, "Suspicious_User");
                return false;
            }

            User user = userOpt.get();
            log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "Starting_Cascade_Delete_For_User");

            // 1. Delete OTP records first (no dependencies)
            try {
                otpRepository.deleteByUser(user);
                log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "Deleted_OTP_Records");
            } catch (Exception e) {
                log.warn("Log_ID: {}, User : {}, message: {}", "AdminService404", userId, "No_OTP_Records_To_Delete");
            }

            // 2. Delete cart items first (they reference cart)
            try {
                Optional<Cart> userCart = cartRepository.findByUserId(userId);
                if (userCart.isPresent()) {
                    cartItemRepository.deleteByCart(userCart.get());
                    log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "Deleted_Cart_Items");
                } else {
                    log.info("Log_ID: {}, User : {}, message: {}", "AdminService404", userId, "No_Cart_Found_For_User");
                }
            } catch (Exception e) {
                log.warn("Log_ID: {}, User : {}, message: {}", "AdminService404", userId, "No_Cart_Items_To_Delete");
            }

            // 3. Delete cart (after cart items are deleted)
            try {
                cartRepository.deleteByUser(user);
                log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "Deleted_Cart");
            } catch (Exception e) {
                log.warn("Log_ID: {}, User : {}, message: {}", "AdminService404", userId, "No_Cart_To_Delete");
            }

            // 4. Delete addresses (no dependencies)
            try {
                addressRepository.deleteByUser(user);
                log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "Deleted_Addresses");
            } catch (Exception e) {
                log.warn("Log_ID: {}, User : {}, message: {}", "AdminService404", userId, "No_Addresses_To_Delete");
            }

            // 5. Delete orders (this will also delete order items due to cascade)
            try {
                List<Order> userOrders = orderRepository.findByUser(user);
                for (Order order : userOrders) {
                    orderRepository.delete(order);
                }
                log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "Deleted_Orders_Count_" + userOrders.size());
            } catch (Exception e) {
                log.warn("Log_ID: {}, User : {}, message: {}", "AdminService404", userId, "No_Orders_To_Delete");
            }

            // 6. Finally delete the user (all dependencies removed)
            userRepository.deleteById(userId);
            log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "User_Deleted_Successfully");

            return true;
        } catch (Exception e) {
            log.error("Log_ID: {}, User : {}, message: {}", "AdminService500", userId, "Error_Deleting_User_" + e.getMessage(), e);
            throw new RuntimeException("Error deleting user: " + e.getMessage());
        }
    }

    public List<Order> getAllOrders() {
        List<Order> orders = orderRepository.findAll();
        log.info("Log_ID: {}, Count : {}, message: {}", "AdminService200", orders.size(), "All_Orders_Fetched");
        return orders;
    }

    public Order updateOrderStatus(Long orderId, Order.OrderStatus status) {
        Optional<Order> orderOpt = orderRepository.findById(orderId);
        if (orderOpt.isEmpty()) {
            log.warn("Log_ID: {}, Order : {}, message: {}", "AdminService404", orderId, "Order_Not_Found_For_Status_Update");
            return null;
        }
        Order order = orderOpt.get();
        order.setStatus(status);
        if (status == Order.OrderStatus.DELIVERED) {
            order.setDeliveryDate(LocalDateTime.now());
        }
        Order savedOrder = orderRepository.save(order);
        log.info("Log_ID: {}, Order : {}, message: {}", "AdminService200", orderId, "Order_Status_Updated_To_" + status);

        // Send order status update email asynchronously / inside a safe try-catch
        try {
            if (savedOrder.getUser() != null && savedOrder.getUser().getEmail() != null) {
                String toEmail = savedOrder.getUser().getEmail();
                String orderNum = savedOrder.getOrderNumber() != null ? savedOrder.getOrderNumber() : savedOrder.getId().toString();
                String subject = "MegaMart Order Update: Order #" + orderNum + " is " + status;
                String content = "Dear " + savedOrder.getUser().getName() + ",\n\n" +
                        "Your MegaMart order #" + orderNum + " status has been updated to: " + status + ".\n\n" +
                        "Order Summary:\n" +
                        "---------------------------------------\n" +
                        "Total Amount: ₹" + String.format("%.2f", savedOrder.getTotalAmount()) + "\n" +
                        "Discount: ₹" + String.format("%.2f", savedOrder.getDiscountAmount()) + "\n" +
                        "Final Amount: ₹" + String.format("%.2f", savedOrder.getFinalAmount()) + "\n\n" +
                        "Thank you for choosing MegaMart!\n" +
                        "MegaMart Team";
                emailService.sendEmail(toEmail, subject, content);
            }
        } catch (Exception e) {
            log.error("Log_ID: {}, Order : {}, message: {}", "AdminService500", savedOrder.getId(), "Order_Status_Email_Send_Failed_" + e.getMessage(), e);
        }

        return savedOrder;
    }

    public boolean deleteOrder(Long orderId) {
        return orderRepository.findById(orderId).map(order -> {
            orderRepository.delete(order);
            log.info("Log_ID: {}, Order : {}, message: {}", "AdminService200", orderId, "Order_Deleted_Successfully");
            return true;
        }).orElseGet(() -> {
            log.warn("Log_ID: {}, Order : {}, message: {}", "AdminService404", orderId, "Order_Not_Found_For_Delete");
            return false;
        });
    }

    public Map<String, Object> getSalesReport(LocalDateTime startDate, LocalDateTime endDate) {
        Map<String, Object> report = new HashMap<>();

        List<Order> ordersInPeriod = orderRepository.findByOrderDateBetween(startDate, endDate);

        double totalSales = ordersInPeriod.stream()
                .mapToDouble(Order::getFinalAmount)
                .sum();

        long totalOrders = ordersInPeriod.size();
        long deliveredOrders = ordersInPeriod.stream()
                .filter(order -> order.getStatus() == Order.OrderStatus.DELIVERED)
                .count();

        report.put("totalSales", totalSales);
        report.put("totalOrders", totalOrders);
        report.put("deliveredOrders", deliveredOrders);
        report.put("periodStart", startDate);
        report.put("periodEnd", endDate);
        report.put("orders", ordersInPeriod);

        log.info("Log_ID: {}, TotalOrders : {}, message: {}", "AdminService200", totalOrders, "Sales_Report_Generated_TotalSales_" + totalSales);
        return report;
    }

    public List<OrderDTO> getAllOrdersDTO() {
        List<OrderDTO> dtos = orderRepository.findAll().stream().map(this::convertToOrderDTO).collect(Collectors.toList());
        log.info("Log_ID: {}, Count : {}, message: {}", "AdminService200", dtos.size(), "All_Orders_DTO_Retrieved");
        return dtos;
    }

    public List<OrderDTO> getOrdersByUserId(Long userId) {
        log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "Fetching_Orders_For_User");

        try {
            // Find user first
            var userOpt = userRepository.findById(userId);
            if (userOpt.isEmpty()) {
                log.warn("Log_ID: {}, User Not Found : {}, message: {}", "AdminService404", userId, "Suspicious_User");
                return new ArrayList<>();
            }

            User user = userOpt.get();

            // Get orders for this user
            List<Order> orders = orderRepository.findByUser(user);

            // Convert to DTOs
            List<OrderDTO> orderDTOs = orders.stream()
                    .map(this::convertToOrderDTO)
                    .collect(Collectors.toList());

            log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "User_Order_DTOs_Retrieved_Count_" + orderDTOs.size());
            return orderDTOs;

        } catch (Exception e) {
            log.error("Log_ID: {}, User : {}, message: {}", "AdminService500", userId, "Error_Fetching_User_Orders_" + e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    public OrderDTO getOrderDTOById(Long orderId) {
        log.info("Log_ID: {}, Order : {}, message: {}", "AdminService200", orderId, "Fetching_Order_DTO_By_Id");

        try {
            var orderOpt = orderRepository.findById(orderId);
            if (orderOpt.isEmpty()) {
                log.warn("Log_ID: {}, Order : {}, message: {}", "AdminService404", orderId, "Order_Not_Found");
                return null;
            }

            Order order = orderOpt.get();
            OrderDTO dto = convertToOrderDTO(order);
            log.info("Log_ID: {}, Order : {}, message: {}", "AdminService200", orderId, "Order_DTO_Retrieved_Successfully");
            return dto;
        } catch (Exception e) {
            log.error("Log_ID: {}, Order : {}, message: {}", "AdminService500", orderId, "Error_Fetching_Order_DTO_" + e.getMessage(), e);
            return null;
        }
    }

    private OrderDTO convertToOrderDTO(Order order) {
        OrderDTO dto = new OrderDTO();
        dto.setId(order.getId());
        dto.setUserName(order.getUser() != null ? order.getUser().getName() : "Unknown");
        dto.setUserEmail(order.getUser() != null ? order.getUser().getEmail() : "Unknown");
        dto.setUserMobileNumber(order.getAddress() != null ? order.getAddress().getPhone() : null);
        dto.setAddress(formatAddress(order.getAddress()));
        dto.setTotalAmount(order.getTotalAmount());
        dto.setDeliveryCharge(order.getDeliveryCharge());
        dto.setDiscountAmount(order.getDiscountAmount());
        dto.setFinalAmount(order.getFinalAmount());
        dto.setStatus(order.getStatus());
        dto.setOrderDate(order.getOrderDate());
        dto.setDeliveryDate(order.getDeliveryDate());

        // Format display strings
        dto.setStatusDisplay(order.getStatus() != null ? order.getStatus().toString() : "UNKNOWN");
        dto.setOrderDateDisplay(order.getOrderDate() != null
                ? order.getOrderDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                : "");
        dto.setDeliveryDateDisplay(order.getDeliveryDate() != null
                ? order.getDeliveryDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                : "");

        // Convert order items - handle null order items
        if (order.getOrderItems() != null && !order.getOrderItems().isEmpty()) {
            dto.setOrderItems(order.getOrderItems().stream()
                    .map(this::convertToOrderItemDTO)
                    .collect(Collectors.toList()));
        } else {
            dto.setOrderItems(new ArrayList<>());
        }

        return dto;
    }

    private OrderItemDTO convertToOrderItemDTO(OrderItem orderItem) {
        OrderItemDTO dto = new OrderItemDTO();
        dto.setId(orderItem.getId());

        // Handle null product
        if (orderItem.getProduct() != null) {
            dto.setProductId(orderItem.getProduct().getId());
            dto.setProductName(orderItem.getProduct().getName());
            dto.setProductBrand(orderItem.getProduct().getBrand());
            dto.setProductImage(orderItem.getProduct().getImageUrl());
            dto.setProductDescription(orderItem.getProduct().getDescription());
            dto.setProductSpecifications(orderItem.getProduct().getSpecifications());
        } else {
            log.warn("Log_ID: {}, OrderItem : {}, message: {}", "AdminService404", orderItem.getId(), "Product_Null_For_OrderItem");
            dto.setProductName("Product Not Found");
            dto.setProductBrand("Unknown");
        }

        dto.setQuantity(orderItem.getQuantity());
        dto.setPrice(orderItem.getPrice());
        dto.setSubtotal(orderItem.getSubtotal());
        return dto;
    }

    private String formatAddress(Address address) {
        if (address == null) {
            return "Address not provided";
        }
        return String.format("%s, %s, %s - %s",
                address.getAddressLine1() != null ? address.getAddressLine1() : "",
                address.getCity() != null ? address.getCity() : "",
                address.getState() != null ? address.getState() : "",
                address.getPostalCode() != null ? address.getPostalCode() : "");
    }

    public List<UserDTO> getAllUsersDTO() {
        List<UserDTO> users = userRepository.findAll().stream()
                .filter(user -> user.getRole() == User.Role.USER)
                .map(this::convertToUserDTO)
                .collect(Collectors.toList());
        log.info("Log_ID: {}, Count : {}, message: {}", "AdminService200", users.size(), "All_Users_DTO_Retrieved");
        return users;
    }

    public UserDTO getUserDTOById(Long userId) {
        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Log_ID: {}, User Not Found : {}, message: {}", "AdminService404", userId, "Suspicious_User");
            return null;
        }
        log.info("Log_ID: {}, User : {}, message: {}", "AdminService200", userId, "User_DTO_Retrieved");
        return convertToUserDTO(userOpt.get());
    }

    private UserDTO convertToUserDTO(User user) {
        UserDTO dto = new UserDTO();
        dto.setId(user.getId());
        dto.setEmail(user.getEmail());
        dto.setName(user.getName());
        dto.setRole(user.getRole());
        dto.setIsVerified(user.getIsVerified());
        dto.setCreatedAt(user.getCreatedAt());
        dto.setUpdatedAt(user.getUpdatedAt());

        // Format display strings
        dto.setRoleDisplay(user.getRole().toString());
        // Ensure proper boolean handling for display
        boolean isVerified = user.getIsVerified() != null ? user.getIsVerified() : false;
        dto.setStatusDisplay(isVerified ? "Verified" : "Unverified");
        try {
            dto.setCreatedAtDisplay(user.getCreatedAt() != null
                    ? user.getCreatedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                    : "");
            dto.setUpdatedAtDisplay(user.getUpdatedAt() != null
                    ? user.getUpdatedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                    : "");
        } catch (Exception e) {
            log.error("Log_ID: {}, User : {}, message: {}", "AdminService500", user.getId(), "Timestamp_Formatting_Error_" + e.getMessage(), e);
            dto.setCreatedAtDisplay("");
            dto.setUpdatedAtDisplay("");
        }

        return dto;
    }
}
