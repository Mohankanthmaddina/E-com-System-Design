package com.example.buildpro.controller;

import com.example.buildpro.dto.CartDTO;
import com.example.buildpro.dto.CartItemDTO;
import com.example.buildpro.model.Cart;
import com.example.buildpro.model.User;
import com.example.buildpro.service.CartService;
import com.example.buildpro.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@Slf4j
@Controller
@RequestMapping("/cart")
public class CartController {

    private final CartService cartService;
    private final UserService userService;

    public CartController(CartService cartService, UserService userService) {
        this.cartService = cartService;
        this.userService = userService;
    }

    // Thymeleaf view for cart page
    @GetMapping("/view")
    public String viewCartPage(@RequestParam Long userId, Model model) {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Request received to view cart page for userId: " + userId, "CART_VIEW_001", "NONE");
        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "User not found for userId: " + userId + ", redirecting to login", "CART_VIEW_002", "ERR_404");
            return "redirect:/login";
        }

        Cart cart = cartService.getOrCreateCart(userOpt.get());
        model.addAttribute("cart", cart);
        model.addAttribute("userId", userId);
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Rendering cart page for userId: " + userId, "CART_VIEW_003", "NONE");
        return "cart";
    }

    @GetMapping("/checkout")
    public String checkoutPage(@RequestParam Long userId) {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Redirecting to checkout page for userId: " + userId, "CART_CHK_001", "NONE");
        return "redirect:/checkout?userId=" + userId;
    }

    // REST API to get cart for userId
    @GetMapping
    public ResponseEntity<CartDTO> getCart(@RequestParam Long userId) {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Fetching cart for userId: " + userId, "CART_GET_001", "NONE");
        Optional<User> userOpt = userService.findById(userId);

        if (userOpt.isEmpty()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "User not found while fetching cart for userId: " + userId, "CART_GET_002", "ERR_404");
            return ResponseEntity.notFound().build();
        }

        User user = userOpt.get();
        Cart cart = cartService.getOrCreateCart(user);

        if (cart == null || cart.getCartItems().isEmpty()) {
            log.info("Message : {}, Log_id : {}, Error Code : {}", "Cart is empty for userId: " + userId, "CART_GET_003", "NONE");
            CartDTO emptyCart = new CartDTO();
            emptyCart.setCartId(cart != null ? cart.getId() : null);
            emptyCart.setItems(new java.util.ArrayList<>());
            return ResponseEntity.ok(emptyCart);
        }

        CartDTO cartDTO = new CartDTO();
        cartDTO.setCartId(cart.getId());
        cartDTO.setItems(
                cart.getCartItems().stream().map(item -> {
                    CartItemDTO dto = new CartItemDTO();
                    dto.setItemId(item.getId());
                    dto.setProductId(item.getProduct().getId());
                    dto.setProductName(item.getProduct().getName());
                    dto.setQuantity(item.getQuantity());
                    dto.setPrice(item.getProduct().getPrice());
                    dto.setSubtotal(item.getQuantity() * item.getProduct().getPrice());
                    dto.setImageUrl(item.getProduct().getImageUrl());
                    return dto;
                }).toList());

        log.info("Message : {}, Log_id : {}, Error Code : {}", "Successfully retrieved cart with " + cartDTO.getItems().size() + " items for userId: " + userId, "CART_GET_004", "NONE");
        return ResponseEntity.ok(cartDTO);
    }

    // Add item to cart
    @PostMapping("/add")
    public ResponseEntity<Cart> addToCart(
            @RequestParam Long userId,
            @RequestParam Long productId,
            @RequestParam(defaultValue = "1") Integer quantity) {

        log.info("Message : {}, Log_id : {}, Error Code : {}", "Request to add productId: " + productId + " (qty: " + quantity + ") to cart for userId: " + userId, "CART_ADD_001", "NONE");
        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "User not found while adding to cart for userId: " + userId, "CART_ADD_002", "ERR_404");
            return ResponseEntity.notFound().build();
        }

        Cart cart = cartService.addToCart(userOpt.get(), productId, quantity);
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Successfully added productId: " + productId + " to cart for userId: " + userId, "CART_ADD_003", "NONE");
        return ResponseEntity.ok(cart);
    }

    // Update cart item quantity
    @PutMapping("/update")
    public ResponseEntity<Cart> updateCartItem(
            @RequestParam Long userId,
            @RequestParam Long itemId,
            @RequestParam Integer quantity) {

        log.info("Message : {}, Log_id : {}, Error Code : {}", "Request to update itemId: " + itemId + " to quantity: " + quantity + " for userId: " + userId, "CART_UPD_001", "NONE");
        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "User not found while updating cart item for userId: " + userId, "CART_UPD_002", "ERR_404");
            return ResponseEntity.notFound().build();
        }

        Cart cart = cartService.updateCartItemQuantity(userOpt.get(), itemId, quantity);
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Successfully updated itemId: " + itemId + " for userId: " + userId, "CART_UPD_003", "NONE");
        return ResponseEntity.ok(cart);
    }

    // Remove item from cart
    @DeleteMapping("/remove")
    public ResponseEntity<Cart> removeFromCart(
            @RequestParam Long userId,
            @RequestParam Long itemId) {

        log.info("Message : {}, Log_id : {}, Error Code : {}", "Request to remove itemId: " + itemId + " from cart for userId: " + userId, "CART_REM_001", "NONE");
        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "User not found while removing cart item for userId: " + userId, "CART_REM_002", "ERR_404");
            return ResponseEntity.notFound().build();
        }

        Cart cart = cartService.removeFromCart(userOpt.get(), itemId);
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Successfully removed itemId: " + itemId + " from cart for userId: " + userId, "CART_REM_003", "NONE");
        return ResponseEntity.ok(cart);
    }

    // Clear entire cart
    @DeleteMapping("/clear")
    public ResponseEntity<Cart> clearCart(@RequestParam Long userId) {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Request to clear cart for userId: " + userId, "CART_CLR_001", "NONE");
        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "User not found while clearing cart for userId: " + userId, "CART_CLR_002", "ERR_404");
            return ResponseEntity.notFound().build();
        }

        Cart cart = cartService.clearCart(userOpt.get());
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Successfully cleared cart for userId: " + userId, "CART_CLR_003", "NONE");
        return ResponseEntity.ok(cart);
    }
}