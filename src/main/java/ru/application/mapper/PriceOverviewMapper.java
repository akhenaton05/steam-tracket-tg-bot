package ru.application.mapper;

import ru.application.entity.PriceOverview;
import ru.application.entity.SteamItem;

public class PriceOverviewMapper {

    public static SteamItem toSteamItem(PriceOverview overview, String itemName) {
        return SteamItem.builder()
                .itemName(itemName)
                .itemPrice(overview.getLowest_price())
                .build();
    }
}
