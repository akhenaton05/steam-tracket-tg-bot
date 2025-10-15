package ru.application.entity;

import lombok.Data;

@Data
public class PriceOverview {
    private boolean success;
    private String lowest_price;
    private String volume;
    private String median_price;
}
