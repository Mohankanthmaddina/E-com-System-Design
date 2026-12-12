package com.example.buildpro.controller;

import com.example.buildpro.model.Category;
import com.example.buildpro.service.ProductService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@Controller
@RequestMapping("/categories")
public class CategoryController {

    private final ProductService productService;

    public CategoryController(ProductService productService) {
        this.productService = productService;
    }

    // Serve the Thymeleaf HTML page with categories data
    @GetMapping("/view")
    public String categoriesPage(Model model) {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Request received to view categories page", "CAT_VIEW_001", "NONE");
        List<Category> categories = productService.getAllCategories();
        model.addAttribute("categories", categories);
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Rendering categories page with " + categories.size() + " categories", "CAT_VIEW_002", "NONE");
        return "categories";
    }

    // JSON endpoint to fetch categories dynamically if needed
    @GetMapping
    @ResponseBody
    public List<Category> getAllCategories() {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Fetching all categories via REST API", "CAT_GET_001", "NONE");
        List<Category> categories = productService.getAllCategories();
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Successfully retrieved " + categories.size() + " categories", "CAT_GET_002", "NONE");
        return categories;
    }

    @GetMapping("/")
    public String redirectToCategories() {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Redirecting from /categories/ to /homepage", "CAT_RED_001", "NONE");
        return "/homepage";
    }

    @PostMapping
    @ResponseBody
    public Category createCategory(@RequestBody Category category) {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Request received to create category: " + (category != null ? category.getName() : "null"), "CAT_CRT_001", "NONE");
        Category createdCategory = productService.createCategory(category);
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Successfully created category with ID: " + createdCategory.getId(), "CAT_CRT_002", "NONE");
        return createdCategory;
    }
}