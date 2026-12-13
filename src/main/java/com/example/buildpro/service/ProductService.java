package com.example.buildpro.service;

import com.example.buildpro.model.Product;
import com.example.buildpro.dto.ProductDTO;
import com.example.buildpro.model.Category;
import com.example.buildpro.repository.ProductRepository;
import com.example.buildpro.repository.CategoryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

//pagination
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Slf4j
@Service
public class ProductService {

    //@Autowired
    private final ProductRepository productRepository;

    // @Autowired is optional when there is only one constructor
    public ProductService(ProductRepository productRepository, CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    private final CategoryRepository categoryRepository;

    private GeminiSearchService geminiSearchService;

    @Autowired
    public void GeminiSearchService(GeminiSearchService geminiSearchService) {
        this.geminiSearchService = geminiSearchService;
    }

    public List<Product> getAllProducts() {
        List<Product> products = productRepository.findAll();
        log.info("Log_ID: {}, Count : {}, message: {}", "ProductService200", products.size(), "All_Products_Retrieved");
        return products;
    }

    public Page<Product> getAllProducts(Pageable pageable) {
        Page<Product> page = productRepository.findAll(pageable);
        log.info("Log_ID: {}, Page : {}, message: {}", "ProductService200", pageable.getPageNumber(), "Paged_Products_Retrieved_Count_" + page.getNumberOfElements());
        return page;
    }

    // New method: convert Product → ProductDTO
    public Page<ProductDTO> getAllProductsDTO(Pageable pageable) {
        Page<ProductDTO> page = productRepository.findAll(pageable).map(product -> {
            ProductDTO dto = new ProductDTO();
            dto.setId(product.getId());
            dto.setName(product.getName());
            dto.setBrand(product.getBrand());
            dto.setDescription(product.getDescription());
            dto.setPrice(product.getPrice());
            dto.setStockQuantity(product.getStockQuantity());
            dto.setImageUrl(product.getImageUrl());
            dto.setSpecifications(product.getSpecifications());
            dto.setCategoryName(product.getCategory() != null ? product.getCategory().getName() : "No Category");
            dto.setCategoryId(product.getCategory() != null ? product.getCategory().getId() : null);
            return dto;
        });
        log.info("Log_ID: {}, Page : {}, message: {}", "ProductService200", pageable.getPageNumber(), "Paged_Product_DTOs_Retrieved_Count_" + page.getNumberOfElements());
        return page;
    }

    public Optional<Product> getProductById(Long id) {
        Optional<Product> productOpt = productRepository.findById(id);
        if (productOpt.isEmpty()) {
            log.warn("Log_ID: {}, Product : {}, message: {}", "ProductService404", id, "Product_Not_Found");
        } else {
            log.info("Log_ID: {}, Product : {}, message: {}", "ProductService200", id, "Product_Retrieved");
        }
        return productOpt;
    }

    public List<Product> getProductsByCategory(String categoryName) {
        List<Product> products = productRepository.findByCategoryName(categoryName);
        log.info("Log_ID: {}, Category : {}, message: {}", "ProductService200", categoryName, "Products_By_Category_Retrieved_Count_" + products.size());
        return products;
    }

    public List<Product> getProductsByBrand(String brand) {
        List<Product> products = productRepository.findByBrand(brand);
        log.info("Log_ID: {}, Brand : {}, message: {}", "ProductService200", brand, "Products_By_Brand_Retrieved_Count_" + products.size());
        return products;
    }

    public List<ProductDTO> getAllProductsDTO() {
        List<ProductDTO> dtos = productRepository.findAll().stream()
                .map(this::convertToDTO)
                .toList();
        log.info("Log_ID: {}, Count : {}, message: {}", "ProductService200", dtos.size(), "All_Product_DTOs_Retrieved");
        return dtos;
    }

    private ProductDTO convertToDTO(Product product) {
        ProductDTO dto = new ProductDTO();
        dto.setId(product.getId());
        dto.setName(product.getName());
        dto.setBrand(product.getBrand());
        dto.setDescription(product.getDescription());
        dto.setPrice(product.getPrice());
        dto.setStockQuantity(product.getStockQuantity());
        dto.setImageUrl(product.getImageUrl());
        dto.setSpecifications(product.getSpecifications());
        dto.setCategoryName(product.getCategory() != null ? product.getCategory().getName() : "No Category");
        dto.setCategoryId(product.getCategory() != null ? product.getCategory().getId() : null);
        return dto;
    }

    public List<Product> searchProducts(String query) {
        try {
            List<ProductDTO> allProductsDTO = getAllProductsDTO();
            List<Long> rankedIds = geminiSearchService.searchProducts(query, allProductsDTO);

            if (rankedIds != null && !rankedIds.isEmpty()) {
                List<Product> unorderedProducts = productRepository.findAllById(rankedIds);
                Map<Long, Product> productMap = new HashMap<>();
                for (Product p : unorderedProducts) {
                    productMap.put(p.getId(), p);
                }

                List<Product> orderedProducts = new ArrayList<>();
                for (Long id : rankedIds) {
                    Product p = productMap.get(id);
                    if (p != null) {
                        orderedProducts.add(p);
                    }
                }
                log.info("Log_ID: {}, Query : {}, message: {}", "ProductService200", query, "Gemini_Search_Completed_Count_" + orderedProducts.size());
                return orderedProducts;
            } else {
                log.info("Log_ID: {}, Query : {}, message: {}", "ProductService204", query, "Gemini_Search_Empty_Falling_Back_To_DB");
            }
        } catch (Exception e) {
            log.warn("Log_ID: {}, Query : {}, message: {}", "ProductService500", query, "Gemini_Search_Failed_Falling_Back_To_DB_" + e.getMessage());
        }

        // Fallback to basic DB search across categories, descriptions, name, and brand
        List<Product> dbResults = productRepository.searchByKeyword(query);
        log.info("Log_ID: {}, Query : {}, message: {}", "ProductService200", query, "DB_Fallback_Search_Completed_Count_" + dbResults.size());
        return dbResults;
    }

    public Product createProduct(Product product) {
        Product saved = productRepository.save(product);
        log.info("Log_ID: {}, Product : {}, message: {}", "ProductService201", saved.getId(), "Product_Created_Successfully");
        return saved;
    }

    public Product updateProduct(Long id, Product productDetails) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Log_ID: {}, Product : {}, message: {}", "ProductService404", id, "Product_Not_Found_For_Update");
                    return new RuntimeException("Product not found with id " + id);
                });

        product.setName(productDetails.getName());
        product.setBrand(productDetails.getBrand());
        product.setDescription(productDetails.getDescription());
        product.setPrice(productDetails.getPrice());
        product.setStockQuantity(productDetails.getStockQuantity());
        product.setImageUrl(productDetails.getImageUrl());
        product.setSpecifications(productDetails.getSpecifications());

        // Handle Category update
        if (productDetails.getCategory() != null && productDetails.getCategory().getId() != null) {
            Category category = categoryRepository.findById(productDetails.getCategory().getId())
                    .orElseThrow(() -> {
                        log.warn("Log_ID: {}, Category : {}, message: {}", "ProductService404", productDetails.getCategory().getId(), "Category_Not_Found_For_Product_Update");
                        return new RuntimeException("Category not found with id " + productDetails.getCategory().getId());
                    });
            product.setCategory(category);
        }

        Product saved = productRepository.save(product);
        log.info("Log_ID: {}, Product : {}, message: {}", "ProductService200", saved.getId(), "Product_Updated_Successfully");
        return saved;
    }

    public boolean deleteProduct(Long id) {
        if (productRepository.existsById(id)) {
            productRepository.deleteById(id);
            log.info("Log_ID: {}, Product : {}, message: {}", "ProductService200", id, "Product_Deleted_Successfully");
            return true;
        }
        log.warn("Log_ID: {}, Product : {}, message: {}", "ProductService404", id, "Product_Not_Found_For_Delete");
        return false;
    }

    public List<Category> getAllCategories() {
        List<Category> categories = categoryRepository.findAll();
        log.info("Log_ID: {}, Count : {}, message: {}", "ProductService200", categories.size(), "All_Categories_Retrieved");
        return categories;
    }

    public Category createCategory(Category category) {
        Category saved = categoryRepository.save(category);
        log.info("Log_ID: {}, Category : {}, message: {}", "ProductService201", saved.getId(), "Category_Created_Successfully");
        return saved;
    }

    public void saveProduct(ProductDTO dto) {
        Product product = new Product();
        product.setName(dto.getName());
        product.setBrand(dto.getBrand());
        product.setPrice(dto.getPrice());
        product.setStockQuantity(dto.getStockQuantity());
        product.setDescription(dto.getDescription());
        product.setSpecifications(dto.getSpecifications());
        product.setImageUrl(dto.getImageUrl()); // Add imageUrl mapping

        Category category = categoryRepository.findById(dto.getCategoryId())
                .orElseThrow(() -> {
                    log.warn("Log_ID: {}, Category : {}, message: {}", "ProductService404", dto.getCategoryId(), "Category_Not_Found_For_Save_Product");
                    return new RuntimeException("Category not found");
                });
        product.setCategory(category);

        Product saved = productRepository.save(product);
        log.info("Log_ID: {}, Product : {}, message: {}", "ProductService201", saved.getId(), "Product_Saved_From_DTO");
    }

    public ProductDTO getProductDTOById(Long id) {
        try {
            Optional<Product> productOpt = productRepository.findById(id);
            if (productOpt.isEmpty()) {
                log.warn("Log_ID: {}, Product : {}, message: {}", "ProductService404", id, "Product_DTO_Not_Found");
                return null;
            }
            Product product = productOpt.get();
            ProductDTO dto = new ProductDTO();
            dto.setId(product.getId());
            dto.setName(product.getName());
            dto.setBrand(product.getBrand());
            dto.setDescription(product.getDescription());
            dto.setPrice(product.getPrice());
            dto.setStockQuantity(product.getStockQuantity());
            dto.setImageUrl(product.getImageUrl());
            dto.setSpecifications(product.getSpecifications());

            // Handle null category gracefully
            if (product.getCategory() != null) {
                dto.setCategoryName(product.getCategory().getName());
                dto.setCategoryId(product.getCategory().getId());
            }

            log.info("Log_ID: {}, Product : {}, message: {}", "ProductService200", id, "Product_DTO_Retrieved");
            return dto;
        } catch (Exception e) {
            log.error("Log_ID: {}, Product : {}, message: {}", "ProductService500", id, "Error_Getting_Product_DTO_" + e.getMessage(), e);
            return null;
        }
    }

    public void updateProduct(Long id, ProductDTO dto) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Log_ID: {}, Product : {}, message: {}", "ProductService404", id, "Product_Not_Found_For_DTO_Update");
                    return new RuntimeException("Product not found");
                });

        product.setName(dto.getName());
        product.setBrand(dto.getBrand());
        product.setPrice(dto.getPrice());
        product.setStockQuantity(dto.getStockQuantity());
        product.setDescription(dto.getDescription());
        product.setSpecifications(dto.getSpecifications());
        product.setImageUrl(dto.getImageUrl());

        Category category = categoryRepository.findById(dto.getCategoryId())
                .orElseThrow(() -> {
                    log.warn("Log_ID: {}, Category : {}, message: {}", "ProductService404", dto.getCategoryId(), "Category_Not_Found_For_DTO_Update");
                    return new RuntimeException("Category not found");
                });
        product.setCategory(category);

        productRepository.save(product);
        log.info("Log_ID: {}, Product : {}, message: {}", "ProductService200", id, "Product_Updated_From_DTO");
    }

    // Category management methods
    public Category getCategoryById(Long id) {
        Category category = categoryRepository.findById(id).orElse(null);
        if (category == null) {
            log.warn("Log_ID: {}, Category : {}, message: {}", "ProductService404", id, "Category_Not_Found");
        } else {
            log.info("Log_ID: {}, Category : {}, message: {}", "ProductService200", id, "Category_Retrieved");
        }
        return category;
    }

    public Category updateCategory(Long id, Category categoryDetails) {
        Optional<Category> categoryOpt = categoryRepository.findById(id);
        if (categoryOpt.isPresent()) {
            Category category = categoryOpt.get();
            category.setName(categoryDetails.getName());
            category.setDescription(categoryDetails.getDescription());
            category.setImageUrl(categoryDetails.getImageUrl());
            Category saved = categoryRepository.save(category);
            log.info("Log_ID: {}, Category : {}, message: {}", "ProductService200", id, "Category_Updated_Successfully");
            return saved;
        }
        log.warn("Log_ID: {}, Category : {}, message: {}", "ProductService404", id, "Category_Not_Found_For_Update");
        return null;
    }

    public boolean deleteCategory(Long id) {
        if (categoryRepository.existsById(id)) {
            categoryRepository.deleteById(id);
            log.info("Log_ID: {}, Category : {}, message: {}", "ProductService200", id, "Category_Deleted_Successfully");
            return true;
        }
        log.warn("Log_ID: {}, Category : {}, message: {}", "ProductService404", id, "Category_Not_Found_For_Delete");
        return false;
    }
}
