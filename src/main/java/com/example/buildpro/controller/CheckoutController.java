package com.example.buildpro.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.buildpro.model.Address;
import com.example.buildpro.model.Cart;
import com.example.buildpro.model.User;
import com.example.buildpro.service.AddressService;
import com.example.buildpro.service.CartService;
import com.example.buildpro.service.UserService;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequestMapping("/checkout")
public class CheckoutController {

    private final CartService cartService;
    private final UserService userService;
    private final AddressService addressService;

    public CheckoutController(CartService cartService, UserService userService, AddressService addressService) {
        this.cartService = cartService;
        this.userService = userService;
        this.addressService = addressService;
    }

    @GetMapping
    public String checkoutPage(@RequestParam Long userId, Model model) {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Accessing checkout page for userId: " + userId, "CHK_GET_001", "NONE");

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "User not found for checkout userId: " + userId, "CHK_GET_002", "ERR_USER_NOT_FOUND");
            return "redirect:/login";
        }

        User user = userOpt.get();
        Cart cart = cartService.getCartByUser(user);

        if (cart == null || cart.getCartItems().isEmpty()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "Cart is empty or null for userId: " + userId, "CHK_GET_003", "ERR_EMPTY_CART");
            return "redirect:/cart/view?userId=" + user.getId();
        }

        List<Address> addresses = addressService.getUserAddresses(user);

        double subtotal = cart.getCartItems().stream()
                .mapToDouble(item -> item.getQuantity() * item.getProduct().getPrice())
                .sum();

        double deliveryCharge = subtotal * 0.05;
        double discount = subtotal > 1000 ? deliveryCharge * 0.15 : 0;
        double total = subtotal + deliveryCharge - discount;

        model.addAttribute("cart", cart);
        model.addAttribute("addresses", addresses);
        model.addAttribute("subtotal", subtotal);
        model.addAttribute("deliveryCharge", deliveryCharge);
        model.addAttribute("discount", discount);
        model.addAttribute("total", total);
        model.addAttribute("userId", user.getId());

        log.info("Message : {}, Log_id : {}, Error Code : {}", "Checkout page loaded successfully for userId: " + userId + " with total: " + total, "CHK_GET_004", "NONE");
        return "checkout";
    }

    @PostMapping("/address")
    public String addAddress(@ModelAttribute Address address, @RequestParam Long userId) {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Adding new address during checkout for userId: " + userId, "CHK_POST_001", "NONE");

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "User not found while adding address for userId: " + userId, "CHK_POST_002", "ERR_USER_NOT_FOUND");
            return "redirect:/login";
        }

        try {
            User user = userOpt.get();
            addressService.createAddress(user, address);
            log.info("Message : {}, Log_id : {}, Error Code : {}", "Address added successfully for userId: " + userId, "CHK_POST_003", "NONE");
            return "redirect:/checkout?userId=" + userId + "&success=Address added successfully";
        } catch (Exception e) {
            log.error("Message : {}, Log_id : {}, Error Code : {}", "Failed to create address for userId: " + userId + " - " + e.getMessage(), "CHK_POST_004", "ERR_ADDRESS_CREATE");
            throw e;
        }
    }

    @GetMapping("/proceed-to-payment")
    public String proceedToPayment(@RequestParam Long addressId, @RequestParam Long userId) {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Proceeding to payment with addressId: " + addressId + " for userId: " + userId, "CHK_PAY_001", "NONE");

        if (userId == null) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "Proceed to payment failed due to null userId", "CHK_PAY_002", "ERR_INVALID_INPUT");
            return "redirect:/login?error=User ID is required";
        }

        Optional<User> userOpt = userService.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "User not found during proceedToPayment for userId: " + userId, "CHK_PAY_003", "ERR_USER_NOT_FOUND");
            return "redirect:/login?error=User not found with ID: " + userId;
        }

        User user = userOpt.get();
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Redirecting userId: " + user.getId() + " to payment checkout with addressId: " + addressId, "CHK_PAY_004", "NONE");
        return "redirect:/payment/checkout?addressId=" + addressId + "&userId=" + userId;
    }
}