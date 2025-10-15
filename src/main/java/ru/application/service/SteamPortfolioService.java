package ru.application.service;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.application.dto.InventoryValueDto;
import ru.application.dto.UserPortfolioDto;
import ru.application.entity.InventoryValueHistory;
import ru.application.entity.TelegramUser;
import ru.application.entity.TrackedUser;
import ru.application.exception.UserNotFoundException;
import ru.application.repository.InventoryValueHistoryRepository;
import ru.application.repository.SteamRepository;
import ru.application.repository.TelegramUserRepository;
import ru.application.repository.TrackedUserRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@Slf4j
@RequiredArgsConstructor
@Service
public class SteamPortfolioService {

    private final SteamRepository steamRepository;
    private final TrackedUserRepository trackedUserRepository;
    private final TelegramUserRepository telegramUserRepository;
    private final InventoryValueHistoryRepository inventoryValueHistoryRepository;
    private final SteamServiceImpl steamService;

    @Transactional(readOnly = true)
    public List<UserPortfolioDto> getUserPortfolio(long userId) {
        TelegramUser telegramUser = telegramUserRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        List<TrackedUser> trackedUsers = telegramUser.getTrackedUsers();

        List<UserPortfolioDto> dtoList = new ArrayList<>();

        for (TrackedUser user : trackedUsers) {
            List<InventoryValueHistory> history = inventoryValueHistoryRepository.findAllBySteamId(user.getSteamId());
            log.info("Found history {}", history);

            dtoList.add(UserPortfolioDto.builder()
                    .steamUsername(user.getSteamName())
                    .initialPrice(history.getFirst().getTotalPrice())
                    .priceNow(history.getLast().getTotalPrice())
                    .difference(history.getLast().getTotalPrice() - history.getFirst().getTotalPrice())
                    .build());
        }
        log.info("Dto list  {}", dtoList);
        return dtoList;
    }

    @Transactional
    public void trackInventory(String steamId, long userId) {
        log.info("Tracking userId {} with steamId{}", userId, steamId);
        // Проверяем или создаём TelegramUser
        TelegramUser telegramUser = telegramUserRepository.findById(userId)
                .orElseGet(() -> {
                    TelegramUser newUser = new TelegramUser();
                    newUser.setUserId(userId);
                    return telegramUserRepository.save(newUser);
                });
        log.info("Telegram user saved successfully {}", telegramUser);
        // Проверяем, существует ли TrackedUser для этого steamId
        TrackedUser trackedUser =  trackedUserRepository.findBySteamId(steamId)
                .orElseGet(() -> {
                    TrackedUser newTrackedUser = TrackedUser.builder()
                            .steamName(steamService.getSteamNameBySteamId(steamId))
                            .steamId(steamId)
                            .telegramUser(telegramUser)
                            .build();
                    return trackedUserRepository.save(newTrackedUser);
                });

        log.info("Tracked user saved successfully {}", trackedUser);
        savePortfolio(steamId);
    }

    @Transactional
    public void savePortfolio(String steamId) {
        //Получаем портфолио юзера
        InventoryValueDto userPortfolio = steamService.getTotalInventoryPrice(steamId);
        log.info("user items value {}", userPortfolio);

        InventoryValueHistory portfolio = InventoryValueHistory.builder()
                .steamId(steamId)
                .trackedDate(LocalDate.now())
                .inventoryComposition(userPortfolio.getInventoryComposition())
                .totalPrice(parseRubles(userPortfolio.getTotalPriceStr()))
                .build();

        log.info("Portfolio created {}", portfolio);
        steamRepository.save(portfolio);
    }

    @Scheduled(cron = "0 0 3 * * *") // каждый день в 3 ночи
    public void trackAllInventories() {
        List<TrackedUser> users = trackedUserRepository.findAll();

        for (TrackedUser user : users) {
            InventoryValueDto dto = steamService.getTotalInventoryPrice(user.getSteamId());

            InventoryValueHistory history = InventoryValueHistory.builder()
                    .steamId(user.getSteamId())
                    .trackedDate(LocalDate.now())
                    .totalPrice(parseRubles(dto.getTotalPriceStr()))
                    .inventoryComposition(dto.getInventoryComposition())
                    .build();

            log.info("Portfolio created {}", history);
            steamRepository.save(history);
        }
    }

    private double parseRubles(String totalPriceStr) {
        if (totalPriceStr == null || totalPriceStr.isBlank()) {
            return 0.0;
        }

        // Удаляем " руб." и заменяем запятую на точку (если нужно)
        String numeric = totalPriceStr
                .replace(" руб.", "")
                .replace(",", ".")
                .trim();

        try {
            return Double.parseDouble(numeric);
        } catch (NumberFormatException e) {
            e.printStackTrace();
            return 0.0;
        }
    }

}
