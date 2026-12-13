package com.example.buildpro.service;

import com.example.buildpro.model.Cart;
import com.example.buildpro.model.CartItem;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.repository.CartRepository;
import com.example.buildpro.repository.CartItemRepository;
import com.example.buildpro.repository.ProductRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

@Slf4j
@Service
@Transactional
public class CartService {

    private final CartRepository cartRepository;

    private final CartItemRepository cartItemRepository;

    private final ProductRepository productRepository;

    public CartService(CartRepository cartRepository, CartItemRepository cartItemRepository, ProductRepository productRepository) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
    }

    public Cart getOrCreateCart(User user) {
        Long userId = user != null ? user.getId() : null;
        Optional<Cart> cartOpt = cartRepository.findByUser(user);
        if (cartOpt.isPresent()) {
            log.info("Log_ID: {}, User : {}, message: {}", "CartService200", userId, "Cart_Found_For_User");
            return cartOpt.get();
        }
        Cart newCart = new Cart();
        newCart.setUser(user);
        Cart savedCart = cartRepository.save(newCart);
        log.info("Log_ID: {}, User : {}, message: {}", "CartService201", userId, "Cart_Created_For_User");
        return savedCart;
    }

    public Cart getCartByUser(User user) {
        Long userId = user != null ? user.getId() : null;
        Cart cart = cartRepository.findByUser(user).orElse(null);
        if (cart == null) {
            log.warn("Log_ID: {}, User : {}, message: {}", "CartService404", userId, "Cart_Not_Found_For_User");
        } else {
            log.info("Log_ID: {}, User : {}, message: {}", "CartService200", userId, "Cart_Retrieved_For_User");
        }
        return cart;
    }

    public Cart addToCart(User user, Long productId, Integer quantity) {
        Long userId = user != null ? user.getId() : null;
        Cart cart = getOrCreateCart(user);
        Optional<Product> productOpt = productRepository.findById(productId);

        if (productOpt.isPresent()) {
            Product product = productOpt.get();

            Optional<CartItem> existingItemOpt = cart.getCartItems().stream()
                    .filter(item -> item.getProduct().getId().equals(productId))
                    .findFirst();

            if (existingItemOpt.isPresent()) {
                CartItem existingItem = existingItemOpt.get();
                existingItem.setQuantity(existingItem.getQuantity() + quantity);
                cartItemRepository.save(existingItem);
                log.info("Log_ID: {}, Product : {}, message: {}", "CartService200", productId, "Cart_Item_Quantity_Incremented_User_" + userId);
            } else {
                CartItem newItem = new CartItem();
                newItem.setCart(cart);
                newItem.setProduct(product);
                newItem.setQuantity(quantity);
                cartItemRepository.save(newItem);
                cart.getCartItems().add(newItem);
                log.info("Log_ID: {}, Product : {}, message: {}", "CartService201", productId, "Product_Added_To_Cart_User_" + userId);
            }

            return cartRepository.save(cart);
        }
        log.warn("Log_ID: {}, Product : {}, message: {}", "CartService404", productId, "Product_Not_Found_For_Add_To_Cart");
        return cart;
    }

    public Cart updateCartItemQuantity(User user, Long itemId, Integer quantity) {
        Long userId = user != null ? user.getId() : null;
        if (quantity < 1) {
            log.info("Log_ID: {}, CartItem : {}, message: {}", "CartService200", itemId, "Quantity_Below_One_Removing_Item");
            removeFromCart(user, itemId);
            return getOrCreateCart(user);
        }

        Optional<CartItem> itemOpt = cartItemRepository.findById(itemId);
        if (itemOpt.isPresent()) {
            CartItem item = itemOpt.get();
            // Validate user ownership safely
            if (item.getCart() != null && item.getCart().getUser() != null &&
                    item.getCart().getUser().getId().equals(user.getId())) {
                item.setQuantity(quantity);
                cartItemRepository.save(item);
                log.info("Log_ID: {}, CartItem : {}, message: {}", "CartService200", itemId, "Cart_Item_Quantity_Updated_To_" + quantity);
                return item.getCart();
            }
            log.warn("Log_ID: {}, User : {}, message: {}", "CartService403", userId, "Unauthorized_Cart_Item_Update_Attempt_" + itemId);
        } else {
            log.warn("Log_ID: {}, CartItem : {}, message: {}", "CartService404", itemId, "Cart_Item_Not_Found_For_Update");
        }
        return getOrCreateCart(user);
    }

    public Cart removeFromCart(User user, Long itemId) {
        Long userId = user != null ? user.getId() : null;
        Optional<CartItem> itemOpt = cartItemRepository.findById(itemId);
        if (itemOpt.isPresent()) {
            CartItem item = itemOpt.get();
            // Validate user ownership safely
            if (item.getCart() != null && item.getCart().getUser() != null &&
                    item.getCart().getUser().getId().equals(user.getId())) {
                cartItemRepository.delete(item);
                log.info("Log_ID: {}, CartItem : {}, message: {}", "CartService200", itemId, "Cart_Item_Removed_User_" + userId);
                return item.getCart();
            }
            log.warn("Log_ID: {}, User : {}, message: {}", "CartService403", userId, "Unauthorized_Cart_Item_Remove_Attempt_" + itemId);
        } else {
            log.warn("Log_ID: {}, CartItem : {}, message: {}", "CartService404", itemId, "Cart_Item_Not_Found_For_Removal");
        }
        return getOrCreateCart(user);
    }

    public Cart clearCart(User user) {
        Long userId = user != null ? user.getId() : null;
        Optional<Cart> cartOpt = cartRepository.findByUser(user);
        if (cartOpt.isPresent()) {
            Cart cart = cartOpt.get();
            cartItemRepository.deleteAll(cart.getCartItems());
            cart.getCartItems().clear();
            Cart savedCart = cartRepository.save(cart);
            log.info("Log_ID: {}, User : {}, message: {}", "CartService200", userId, "Cart_Cleared_Successfully");
            return savedCart;
        }
        log.warn("Log_ID: {}, User : {}, message: {}", "CartService404", userId, "Cart_Not_Found_To_Clear");
        return getOrCreateCart(user);
    }
}
