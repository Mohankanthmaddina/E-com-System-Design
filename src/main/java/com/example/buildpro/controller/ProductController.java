package com.example.buildpro.controller;

import com.example.buildpro.model.Product;
import com.example.buildpro.dto.ProductDTO;
import com.example.buildpro.model.Category;

import com.example.buildpro.service.CartService;
import com.example.buildpro.service.ProductService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import com.example.buildpro.model.User;
import com.example.buildpro.service.UserService;
import java.util.Map;

//pagination
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/products")
public class ProductController {

    private final UserService userService;

    private final CartService cartService;

    private final ProductService productService;

    public ProductController(ProductService productService, UserService userService, CartService cartService) {
        this.productService = productService;
        this.userService = userService;
        this.cartService = cartService;
    }

    @GetMapping
    public ResponseEntity<Page<Product>> getProducts(
            @PageableDefault(page = 0, size = 10, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {

        log.info("message : Fetch All Products Initiated, Log_Id : {}, page : {}, size : {}",
                "Product200", pageable.getPageNumber(), pageable.getPageSize());

        log.info("message : All Products Retrieved Successfully, Log_Id : {}, page : {}, size : {}",
                "Product201", pageable.getPageNumber(), pageable.getPageSize());

        return ResponseEntity.ok(productService.getAllProducts(pageable));
    }

    @GetMapping("/category/{categoryName}")
    public ResponseEntity<List<Product>> getProductsByCategory(@PathVariable String categoryName) {

        log.info("message : Fetch Products By Category Initiated, Log_Id : {}, category_name : {}",
                "Product202", categoryName);

        log.info("message : Products By Category Retrieved Successfully, Log_Id : {}, category_name : {}",
                "Product203", categoryName);

        return ResponseEntity.ok(productService.getProductsByCategory(categoryName));
    }

    @GetMapping("/brand/{brand}")
    public ResponseEntity<List<Product>> getProductsByBrand(@PathVariable String brand) {

        log.info("message : Fetch Products By Brand Initiated, Log_Id : {}, brand : {}",
                "Product204", brand);

        log.info("message : Products By Brand Retrieved Successfully, Log_Id : {}, brand : {}",
                "Product205", brand);

        return ResponseEntity.ok(productService.getProductsByBrand(brand));
    }

    @GetMapping("/search")
    public ResponseEntity<List<ProductDTO>> searchProducts(@RequestParam String q) {

        log.info("message : Product Search Initiated, Log_Id : {}, search_query : {}",
                "Product206", q);

        List<Product> products = productService.searchProducts(q);
        List<ProductDTO> productDTOs = products.stream()
                .map(product -> {
                    ProductDTO dto = new ProductDTO();
                    dto.setId(product.getId());
                    dto.setName(product.getName());
                    dto.setBrand(product.getBrand());
                    dto.setPrice(product.getPrice());
                    dto.setDescription(product.getDescription());
                    dto.setStockQuantity(product.getStockQuantity());
                    dto.setImageUrl(product.getImageUrl());
                    dto.setSpecifications(product.getSpecifications());
                    dto.setCategoryName(
                            product.getCategory() != null ? product.getCategory().getName() : "No Category");
                    dto.setCategoryId(product.getCategory() != null ? product.getCategory().getId() : null);
                    return dto;
                })
                .collect(java.util.stream.Collectors.toList());

        log.info("message : Product Search Completed Successfully, Log_Id : {}, search_query : {}, result_count : {}",
                "Product207", q, productDTOs.size());

        return ResponseEntity.ok(productDTOs);
    }

    @GetMapping("/categories")
    public ResponseEntity<List<Category>> getAllCategories() {

        log.info("message : Fetch All Categories Initiated, Log_Id : {}", "Product208");

        log.info("message : All Categories Retrieved Successfully, Log_Id : {}", "Product209");

        return ResponseEntity.ok(productService.getAllCategories());
    }

    // Add to cart endpoint
    @PostMapping("/add/{productId}")
    @ResponseBody
    public ResponseEntity<String> addToCart(@PathVariable Long productId,
                                            @RequestBody Map<String, Object> requestBody) {

        log.info("message : Add Product To Cart Initiated, Log_Id : {}, product_id : {}",
                "Product210", productId);

        try {
            Long userId = Long.valueOf(requestBody.get("userId").toString());

            log.info("message : Add To Cart Request Received, Log_Id : {}, user_id : {}, product_id : {}",
                    "Product211", userId, productId);

            // Get user
            Optional<User> userOpt = userService.findById(userId);
            if (userOpt.isEmpty()) {

                log.warn("message : User Not Found While Adding Product To Cart, Log_Id : {}, user_id : {}, product_id : {}",
                        "Product212", userId, productId);

                return ResponseEntity.badRequest().body("User not found");
            }

            // Add to cart using cart service
            cartService.addToCart(userOpt.get(), productId, 1);

            log.info("message : Product Added To Cart Successfully, Log_Id : {}, user_id : {}, product_id : {}",
                    "Product213", userId, productId);

            return ResponseEntity.ok("Product added to cart successfully");
        } catch (Exception e) {

            log.error("message : Error Adding Product To Cart, Log_Id : {}, product_id : {}, error : {}",
                    "Product214", productId, e.getMessage(), e);

            return ResponseEntity.badRequest().body("Error adding product to cart: " + e.getMessage());
        }
    }
}
