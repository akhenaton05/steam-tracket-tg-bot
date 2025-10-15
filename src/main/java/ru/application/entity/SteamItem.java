package ru.application.entity;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SteamItem {
    private String itemName;
    private String itemPrice;
}
