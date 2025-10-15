package ru.application.dto;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class InventoryValueDto {
    private String totalPriceStr;
    private Map<String, Integer> items;
    private String inventoryComposition;
}
