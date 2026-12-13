package com.example.buildpro.controller;

import com.example.buildpro.service.ReportsService;
import com.example.buildpro.dto.CategorySalesReport;
import com.example.buildpro.dto.TrendingItemReport;
import com.example.buildpro.dto.SalesSummaryReport;
import com.example.buildpro.dto.MonthlySalesData;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequestMapping("/admin/reports")
public class ReportsController {

    private final ReportsService reportsService;

    public ReportsController(ReportsService reportsService) {
        this.reportsService = reportsService;
    }

    @GetMapping
    public String reportsPage(Model model) {

        log.info("message : Admin Reports Page Requested, Log_Id : {}", "Reports200");

        try {

            // Get analytics data
            log.info("message : Fetching Category Sales Report, Log_Id : {}", "Reports201");
            List<CategorySalesReport> topCategories = reportsService.getMostBuyingCategories();

            log.info("message : Fetching Trending Items Report, Log_Id : {}", "Reports202");
            List<TrendingItemReport> trendingItems = reportsService.getMostTrendingItems();

            log.info("message : Fetching Sales Summary Report, Log_Id : {}", "Reports203");
            SalesSummaryReport salesSummary = reportsService.getSalesSummary();

            log.info("message : Fetching Monthly Sales Report, Log_Id : {}", "Reports204");
            List<MonthlySalesData> monthlySales = reportsService.getMonthlySalesData();

            // Add data to model
            model.addAttribute("topCategories", topCategories);
            model.addAttribute("trendingItems", trendingItems);
            model.addAttribute("salesSummary", salesSummary);
            model.addAttribute("monthlySales", monthlySales);

            log.info("message : Admin Reports Loaded Successfully, Log_Id : {}, category_count : {}, trending_item_count : {}, monthly_sales_count : {}",
                    "Reports205", topCategories.size(), trendingItems.size(), monthlySales.size());

            return "admin-reports";
        } catch (Exception e) {

            log.error("message : Error Loading Admin Reports, Log_Id : {}, error : {}",
                    "Reports206", e.getMessage(), e);

            model.addAttribute("error", "Error loading reports: " + e.getMessage());
            // Add empty defaults to prevent Thymeleaf from crashing when evaluating
            // variables
            model.addAttribute("topCategories", java.util.Collections.emptyList());
            model.addAttribute("trendingItems", java.util.Collections.emptyList());
            model.addAttribute("salesSummary", new SalesSummaryReport(0.0, 0, 0, 0, 0, 0, 0.0));
            model.addAttribute("monthlySales", java.util.Collections.emptyList());

            log.warn("message : Empty Default Report Data Added After Failure, Log_Id : {}", "Reports207");

            return "admin-reports";
        }
    }
}
