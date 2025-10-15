package ru.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import ru.application.config.SteamConfig;
import ru.application.dto.InventoryValueDto;
import ru.application.entity.ItemWithTotal;
import ru.application.entity.PriceOverview;
import ru.application.entity.SteamItem;
import ru.application.mapper.PriceOverviewMapper;

import java.net.URI;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SteamServiceImpl implements SteamService {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final SteamConfig steamConfig;

    private static final String PRICE_URL = "https://steamcommunity.com/market/priceoverview/";
    private static final String USERNAME_URL = "https://api.steampowered.com/ISteamUser/GetPlayerSummaries/v0002/";

    @Override
    public SteamItem getItemValue(String itemName) {
        log.info("Fetching price for item: {}", itemName);
        String url = UriComponentsBuilder.fromHttpUrl(PRICE_URL)
                .queryParam("appid", "730")
                .queryParam("currency", "5") // RUB
                .queryParam("market_hash_name", itemName)
                .toUriString();
        log.debug("Price URL: {}", url);

        try {
            RequestEntity<Void> request = new RequestEntity<>(HttpMethod.GET, URI.create(url));
            String response = restTemplate.exchange(request, String.class).getBody();

            if (response == null || response.trim().isEmpty()) {
                log.error("Empty response from Steam API for item: {}", itemName);
                return null;
            }
            log.debug("Response received: {}", response);

            PriceOverview priceResponse = objectMapper.readValue(response, PriceOverview.class);
            log.info("Price for {}: {}", itemName, priceResponse.getLowest_price());

            return PriceOverviewMapper.toSteamItem(priceResponse, itemName);
        } catch (HttpClientErrorException e) {
            log.error("HTTP Error fetching price for {}: Status {}, Response: {}",
                    itemName, e.getStatusCode(), e.getResponseBodyAsString());
            return null;
        } catch (Exception e) {
            log.error("Error fetching price for {}: {}", itemName, e.getMessage(), e);
            return null;
        }
    }

    private String getInventory(String steamId) {
        String url = "https://steamcommunity.com/inventory/" + steamId + "/730/2?l=english";
        log.info("Fetching inventory for steamId: {}", steamId);

        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.USER_AGENT, "Mozilla/5.0");
        headers.set(HttpHeaders.ACCEPT, "application/json");

        HttpEntity<Void> request = new HttpEntity<>(headers);

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    request,
                    String.class
            );

            log.info("Inventory fetched successfully for steamId: {}", steamId);
            return response.getBody();
        } catch (HttpClientErrorException e) {
            log.error("Steam API error for inventory {}: {} - {}",
                    steamId, e.getStatusCode(), e.getResponseBodyAsString());
            return null;
        } catch (Exception e) {
            log.error("Error fetching inventory for {}: {}", steamId, e.getMessage(), e);
            return null;
        }
    }

    private Map<String, Integer> extractTradableItemsWithAmount(String json) {
        Map<String, Integer> marketHashToAmount = new HashMap<>();
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(json);

            JsonNode assets = root.path("assets");
            JsonNode descriptions = root.path("descriptions");

            // Карта classid_instanceid → description
            Map<String, JsonNode> classInstanceToDescription = new HashMap<>();
            for (JsonNode desc : descriptions) {
                String classid = desc.path("classid").asText();
                String instanceid = desc.path("instanceid").asText();
                classInstanceToDescription.put(classid + "_" + instanceid, desc);
            }

            for (JsonNode asset : assets) {
                String classid = asset.path("classid").asText();
                String instanceid = asset.path("instanceid").asText();
                int amount = asset.path("amount").asInt(1);

                String key = classid + "_" + instanceid;
                JsonNode desc = classInstanceToDescription.get(key);
                if (desc == null) continue;

                int tradable = desc.path("tradable").asInt(0);
                if (tradable != 1) continue;

                String marketHashName = desc.path("market_hash_name").asText();
                if (marketHashName == null || marketHashName.isEmpty()) continue;

                marketHashToAmount.merge(marketHashName, amount, Integer::sum);
            }

        } catch (Exception e) {
            log.error("Error extracting tradable items: {}", e.getMessage(), e);
        }
        return marketHashToAmount;
    }

    @Override
    public InventoryValueDto getTotalInventoryPrice(String steamId) {
        String jsonBody = getInventory(steamId);
        if (jsonBody == null) {
            log.warn("Could not fetch inventory for steamId: {}", steamId);
            return InventoryValueDto.builder()
                    .totalPriceStr("0.00 руб.")
                    .items(new HashMap<>())
                    .inventoryComposition("")
                    .build();
        }

        Map<String, Integer> tradableItems = extractTradableItemsWithAmount(jsonBody);
        log.info("Found {} tradable items for steamId: {}", tradableItems.size(), steamId);

        List<ItemWithTotal> itemsWithTotals = new ArrayList<>();

        for (Map.Entry<String, Integer> entry : tradableItems.entrySet()) {
            String itemName = entry.getKey();
            int amount = entry.getValue();

            SteamItem item = getItemValue(itemName);
            String priceStr = item != null ? item.getItemPrice() : null;

            if (priceStr == null || priceStr.isEmpty()) {
                log.debug("No price for item: {}", itemName);
                continue;
            }

            double price = parsePrice(priceStr);
            double total = price * amount;

            itemsWithTotals.add(new ItemWithTotal(itemName, amount, price, total));
        }

        itemsWithTotals.sort(Comparator.comparingDouble(ItemWithTotal::getTotal).reversed());

        double totalPrice = 0.0;
        StringBuilder inventoryComposition = new StringBuilder();

        for (ItemWithTotal item : itemsWithTotals) {
            totalPrice += item.getTotal();

            if (item.getTotal() >= 50) {
                inventoryComposition
                        .append("🧱 ").append(item.getName()).append("\n")
                        .append(String.format("Qty: %d | Price: %.2f руб. | Total: %.2f руб.\n\n",
                                item.getAmount(), item.getPrice(), item.getTotal()));
            }
        }

        log.info("Total inventory value for {}: {}", steamId, totalPrice);

        return InventoryValueDto.builder()
                .totalPriceStr(String.format("%.2f руб.", totalPrice))
                .items(tradableItems)
                .inventoryComposition(inventoryComposition.toString().trim())
                .build();
    }

    private double parsePrice(String priceStr) {
        if (priceStr == null || priceStr.isEmpty()) {
            return 0.0;
        }

        String noSpaces = priceStr.replaceAll("[\\s\\u00A0]+", "");
        String cleaned = noSpaces.replaceAll("[^0-9,\\.]", "");
        cleaned = cleaned.replace(',', '.');

        if (cleaned.endsWith(".")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }

        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            log.error("Error parsing price: {}", priceStr, e);
            return 0.0;
        }
    }

    @Override
    public String getSteamNameBySteamId(String steamId) {
        log.info("Fetching Steam username for steamId: {}", steamId);
        String url = UriComponentsBuilder.fromHttpUrl(USERNAME_URL)
                .queryParam("key", steamConfig.getApiKey())
                .queryParam("steamids", steamId)
                .toUriString();
        log.debug("Username URL: {}", url);

        try {
            RequestEntity<Void> request = new RequestEntity<>(HttpMethod.GET, URI.create(url));
            String response = restTemplate.exchange(request, String.class).getBody();

            if (response == null || response.trim().isEmpty()) {
                log.error("Empty response from Steam API for steamId: {}", steamId);
                return null;
            }
            log.debug("Response received: {}", response);

            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(response);
            JsonNode players = root.path("response").path("players");

            if (players.isArray() && !players.isEmpty()) {
                String personaname = players.get(0).path("personaname").asText();
                log.info("Steam username for {}: {}", steamId, personaname);
                return personaname;
            } else {
                log.warn("No player data found for steamId: {}", steamId);
                return null;
            }
        } catch (Exception e) {
            log.error("Error fetching steam username for {}: {}", steamId, e.getMessage(), e);
            return null;
        }
    }
}