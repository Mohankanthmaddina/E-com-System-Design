package com.example.buildpro.dto;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class MonthlySalesData {
    private String month;
    private Double sales;

    public MonthlySalesData(String month, Double sales) {
        this.month = month;
        this.sales = sales;
    }

}
