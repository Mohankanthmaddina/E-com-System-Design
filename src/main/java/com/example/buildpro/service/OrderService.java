package com.example.buildpro.service;

import com.example.buildpro.model.*;
import com.example.buildpro.repository.*;
import com.example.buildpro.event.OrderPlacedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@Transactional
public class OrderService {

    private final OrderRepository orderRepository;

    private final CartService cartService;

    private final ProductRepository productRepository;

    private final AddressRepository addressRepository;

    private final WalletRepository walletRepository;

    private final WalletTransactionRepository walletTransactionRepository;

    private final ApplicationEventPublisher eventPublisher;

    @org.springframework.beans.factory.annotation.Value("${delivery.charge.base:200.0}")
    private Double baseDeliveryCharge;

    @org.springframework.beans.factory.annotation.Value("${delivery.charge.high.value:100.0}")
    private Double highValueDeliveryCharge;

    @org.springframework.beans.factory.annotation.Value("${delivery.charge.threshold:5000.0}")
    private Double deliveryChargeThreshold;

    public OrderService(OrderRepository orderRepository, CartService cartService, ProductRepository productRepository, AddressRepository addressRepository, WalletRepository walletRepository, WalletTransactionRepository walletTransactionRepository, ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.cartService = cartService;
        this.productRepository = productRepository;
        this.addressRepository = addressRepository;
        this.walletRepository = walletRepository;
        this.walletTransactionRepository = walletTransactionRepository;
        this.eventPublisher = eventPublisher;
    }

    public Order createOrder(User user, Long addressId) {
        Long userId = user != null ? user.getId() : null;
        Optional<Address> addressOpt = addressRepository.findByIdAndUser(addressId, user);
        if (addressOpt.isEmpty()) {
            log.warn("Log_ID: {}, Address : {}, message: {}", "OrderService404", addressId, "Address_Not_Found_For_User_" + userId);
            throw new RuntimeException("Address not found");
        }

        Cart cart = cartService.getOrCreateCart(user);
        if (cart.getCartItems().isEmpty()) {
            log.warn("Log_ID: {}, User : {}, message: {}", "OrderService400", userId, "Cart_Is_Empty_Cannot_Create_Order");
            throw new RuntimeException("Cart is empty");
        }

        // Calculate order totals
        double subtotal = cart.getCartItems().stream()
                .mapToDouble(item -> item.getProduct().getPrice() * item.getQuantity())
                .sum();

        double deliveryCharge = subtotal * 0.05;
        double discount = subtotal > 1000 ? deliveryCharge * 0.15 : 0;
        double finalAmount = subtotal + deliveryCharge - discount;

        // Create order
        Order order = new Order();
        order.setUser(user);
        order.setAddress(addressOpt.get());
        order.setTotalAmount(subtotal);
        order.setDeliveryCharge(deliveryCharge);
        order.setDiscountAmount(discount);
        order.setFinalAmount(finalAmount);
        order.setStatus(Order.OrderStatus.PENDING); // Default to PENDING

        // Create order items
        for (CartItem cartItem : cart.getCartItems()) {
            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(cartItem.getProduct());
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setPrice(cartItem.getProduct().getPrice());
            orderItem.setSubtotal(cartItem.getProduct().getPrice() * cartItem.getQuantity());
            order.getOrderItems().add(orderItem);

            // Update product stock ATOMICALLY
            int updatedRows = productRepository.decrementStock(cartItem.getProduct().getId(), cartItem.getQuantity());
            if (updatedRows == 0) {
                log.warn("Log_ID: {}, Product : {}, message: {}", "OrderService409", cartItem.getProduct().getId(), "Insufficient_Stock_For_Product_" + cartItem.getProduct().getName());
                throw new RuntimeException("Insufficient stock for product: " + cartItem.getProduct().getName());
            }
        }

        Order savedOrder = orderRepository.save(order);

        // Clear cart
        cartService.clearCart(user);

        // Publish async event — wallet cashback runs off the HTTP thread
        // so the checkout response reaches the user immediately.
        eventPublisher.publishEvent(new OrderPlacedEvent(this, user, discount));

        log.info("Log_ID: {}, Order : {}, message: {}", "OrderService201", savedOrder.getId(), "Order_Created_Successfully_User_" + userId);
        return savedOrder;
    }

    private double calculateDeliveryCharge(double subtotal, Address address) {
        if (subtotal > deliveryChargeThreshold) {
            return highValueDeliveryCharge;
        }
        return baseDeliveryCharge;
    }

    private double calculateClusterDiscount(User user, Address address, double deliveryCharge) {
        // Implement cluster discount logic
        // Check for nearby orders within same Postal Code in last 24 hours
        List<Order> nearbyOrders = findNearbyOrders(address.getPostalCode());

        // Discount applicable if there are other orders in the same cluster (postal
        // code)
        if (!nearbyOrders.isEmpty()) {
            // Apply 5% discount on delivery charge
            return deliveryCharge * 0.05;
        }
        return 0.0;
    }

    private List<Order> findNearbyOrders(String postalCode) {
        if (postalCode == null || postalCode.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return java.util.Collections.emptyList();
    }

    private void applyClusterBenefits(User user, double discountAmount) {
        // Only apply benefits if a discount was ACTUALLY given
        if (discountAmount > 0) {
            Wallet wallet = walletRepository.findByUser(user)
                    .orElseGet(() -> {
                        Wallet newWallet = new Wallet();
                        newWallet.setUser(user);
                        return walletRepository.save(newWallet);
                    });

            wallet.setBalance(wallet.getBalance() + discountAmount);
            walletRepository.save(wallet);

            // Create wallet transaction
            WalletTransaction transaction = new WalletTransaction();
            transaction.setWallet(wallet);
            transaction.setAmount(discountAmount);
            transaction.setType(WalletTransaction.TransactionType.CREDIT);
            transaction.setDescription("Cluster discount cashback"); // Clarified description
            walletTransactionRepository.save(transaction);
            log.info("Log_ID: {}, User : {}, message: {}", "OrderService200", user != null ? user.getId() : null, "Cluster_Discount_Cashback_Credited_" + discountAmount);
        }
    }

    public List<Order> getUserOrders(User user) {
        Long userId = user != null ? user.getId() : null;
        List<Order> orders = orderRepository.findByUserOrderByOrderDateDesc(user);
        log.info("Log_ID: {}, User : {}, message: {}", "OrderService200", userId, "User_Orders_Retrieved_Count_" + orders.size());
        return orders;
    }

    public Optional<Order> getOrderById(Long orderId, User user) {
        Long userId = user != null ? user.getId() : null;
        Optional<Order> orderOpt = orderRepository.findById(orderId);
        if (orderOpt.isPresent() && orderOpt.get().getUser().getId().equals(userId)) {
            log.info("Log_ID: {}, Order : {}, message: {}", "OrderService200", orderId, "Order_Retrieved_For_User_" + userId);
            return orderOpt;
        }
        log.warn("Log_ID: {}, Order : {}, message: {}", "OrderService404", orderId, "Order_Not_Found_Or_Unauthorized_User_" + userId);
        return Optional.empty();
    }

    public List<Order> getAllOrders() {
        List<Order> orders = orderRepository.findAll();
        log.info("Log_ID: {}, Count : {}, message: {}", "OrderService200", orders.size(), "All_Orders_Retrieved");
        return orders;
    }

    public Order updateOrderStatus(Long orderId, Order.OrderStatus status) {
        Optional<Order> orderOpt = orderRepository.findById(orderId);
        if (orderOpt.isPresent()) {
            Order order = orderOpt.get();
            order.setStatus(status);
            if (status == Order.OrderStatus.DELIVERED) {
                order.setDeliveryDate(LocalDateTime.now());
            }
            Order savedOrder = orderRepository.save(order);
            log.info("Log_ID: {}, Order : {}, message: {}", "OrderService200", orderId, "Order_Status_Updated_To_" + status);
            return savedOrder;
        }
        log.warn("Log_ID: {}, Order : {}, message: {}", "OrderService404", orderId, "Order_Not_Found_For_Status_Update");
        return null;
    }
}
