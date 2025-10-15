package ru.application.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

// Вспомогательный класс для хранения данных по элементу с суммой
@Data
@Builder
@AllArgsConstructor
public class ItemWithTotal {
    private final String name;
    private final int amount;
    private final double price;
    private final double total;
}