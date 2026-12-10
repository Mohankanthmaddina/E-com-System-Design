package com.example.buildpro.controller;

import com.example.buildpro.dto.OrderDTO;
import com.example.buildpro.dto.ProductDTO;
import com.example.buildpro.dto.UserDTO;
import com.example.buildpro.model.Category;
import com.example.buildpro.model.Order;
import com.example.buildpro.model.Product;
import com.example.buildpro.model.User;
import com.example.buildpro.service.AdminService;
import com.example.buildpro.service.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
//loggers
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/admin")
public class AdminRestController {

    private final AdminService adminService;

    private final ProductService productService;

    public AdminRestController(AdminService adminService, ProductService productService) {
        this.adminService = adminService;
        this.productService = productService;
    }

    // --- DASHBOARD ---
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getDashboardStats() {
        return ResponseEntity.ok(adminService.getDashboardStats());
    }

    // --- PRODUCTS ---
    @GetMapping("/products")
    public ResponseEntity<List<Product>> getAllProducts() {
        return ResponseEntity.ok(productService.getAllProducts());
    }

    @PostMapping("/products")
    public ResponseEntity<?> addProduct(@RequestBody ProductDTO productDTO) {
        try {
            productService.saveProduct(productDTO);
            log.info("message : Product Added Successfully, Log_Id : {},product_id : {}","AdminProduct200",productDTO.getId());
            return ResponseEntity.ok(Map.of("message", "Product added successfully"));
        } catch (Exception e) {
            log.warn("message : Failed Add Product ,Log_Id :{} product_id : {}","AdminProduct401",productDTO.getId());
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PutMapping("/products/{id}")
    public ResponseEntity<?> updateProduct(@PathVariable Long id, @RequestBody ProductDTO productDTO) {
        try {
            productService.updateProduct(id, productDTO);
            log.info("message : Product Updated Successfully, Log_Id : {},product_id : {}","AdminProduct202",productDTO.getId());
            return ResponseEntity.ok(Map.of("message", "Product updated successfully"));
        } catch (Exception e) {
            log.warn("message : Failed Update Product ,Log_Id :{} product_id : {}","AdminProduct401",productDTO.getId());
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<?> deleteProduct(@PathVariable Long id) {
        boolean deleted = productService.deleteProduct(id);
        return deleted ? ResponseEntity.ok().build() : ResponseEntity.notFound().build();
    }

    // --- CATEGORIES ---
    @GetMapping("/categories")
    public ResponseEntity<List<Category>> getAllCategories() {
        return ResponseEntity.ok(productService.getAllCategories());
    }

    @PostMapping("/categories")
    public ResponseEntity<?> addCategory(@RequestBody Category category) {
        try {
            productService.createCategory(category);

            return ResponseEntity.ok(Map.of("message", "Category added successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<?> updateCategory(@PathVariable Long id, @RequestBody Category category) {
        try {
            productService.updateCategory(id, category);
            log.info("message : Category Updated Successfully, Log_Id : {},category_id: {}","AdminCategory202",category.getId());
            return ResponseEntity.ok(Map.of("message", "Category updated successfully"));
        } catch (Exception e) {
            log.info("message : Failed to Update Category {}, Log_Id : {},category_id: {}",e.getMessage(),"AdminCategory401",category.getId());
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<?> deleteCategory(@PathVariable Long id) {
        boolean deleted = productService.deleteCategory(id);
        return deleted ? ResponseEntity.ok().build() : ResponseEntity.notFound().build();
    }

    // --- ORDERS ---
    @GetMapping("/orders")
    public ResponseEntity<List<OrderDTO>> getAllOrders() {
        return ResponseEntity.ok(adminService.getAllOrdersDTO());
    }

    @PutMapping("/orders/{id}/status")
    public ResponseEntity<?> updateOrderStatus(@PathVariable Long id, @RequestParam Order.OrderStatus status) {
        Order updatedOrder = adminService.updateOrderStatus(id, status);
        return updatedOrder != null ? ResponseEntity.ok(updatedOrder) : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/orders/{id}")
    public ResponseEntity<?> deleteOrder(@PathVariable Long id) {
        boolean deleted = adminService.deleteOrder(id);
        return deleted ? ResponseEntity.ok().build() : ResponseEntity.notFound().build();
    }

    // --- USERS ---
    @GetMapping("/users")
    public ResponseEntity<List<UserDTO>> getAllUsers() {
        return ResponseEntity.ok(adminService.getAllUsersDTO());
    }

    @PutMapping("/users/{id}/verification")
    public ResponseEntity<?> toggleUserVerification(@PathVariable Long id, @RequestParam boolean isVerified) {
        User updatedUser = adminService.toggleUserVerification(id, isVerified);
        return updatedUser != null ? ResponseEntity.ok(updatedUser) : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        boolean deleted = adminService.deleteUser(id);
        return deleted ? ResponseEntity.ok().build() : ResponseEntity.notFound().build();
    }

    @GetMapping("/sales-report")
    public ResponseEntity<?> getSalesReport(@RequestParam String startDate, @RequestParam String endDate) {
        try {
            LocalDateTime start = LocalDateTime.parse(startDate);
            LocalDateTime end = LocalDateTime.parse(endDate);
            log.info("message : Sales Report Generated Successfully, Log_id : {}","SalesReport200");
            return ResponseEntity.ok(adminService.getSalesReport(start, end));
        } catch (Exception e) {
            log.info("message : Failed Sales Report Generation, Log_id : {}","SalesReport401");
            return ResponseEntity.badRequest().body("Invalid date format. Use ISO-8601 (YYYY-MM-DDTHH:MM:SS)");
        }
    }
}
