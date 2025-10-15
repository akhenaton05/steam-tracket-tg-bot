package ru.application.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserPortfolioDto {
    private String steamUsername;
    private Double initialPrice;
    private Double priceNow;
    private Double difference;
}
