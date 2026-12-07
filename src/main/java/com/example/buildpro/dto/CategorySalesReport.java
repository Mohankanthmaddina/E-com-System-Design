package com.example.buildpro.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CategorySalesReport {
    private String categoryName;
    private Long totalQuantity;
    private Long categoryId;

    public CategorySalesReport(String categoryName, Long totalQuantity, Long categoryId) {
        this.categoryName = categoryName;
        this.totalQuantity = totalQuantity;
        this.categoryId = categoryId;
    }

}
