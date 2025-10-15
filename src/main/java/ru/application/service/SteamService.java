package ru.application.service;

import ru.application.dto.InventoryValueDto;
import ru.application.entity.SteamItem;

public interface SteamService {
    SteamItem getItemValue(String itemName);
    InventoryValueDto getTotalInventoryPrice(String steamId);
    String getSteamNameBySteamId(String steamId);
}
