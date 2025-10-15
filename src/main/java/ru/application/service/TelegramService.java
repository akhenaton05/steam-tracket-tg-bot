package ru.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import ru.application.config.TelegramBotConfig;
import ru.application.dto.InventoryValueDto;
import ru.application.dto.UserPortfolioDto;
import ru.application.entity.SteamItem;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class TelegramService extends TelegramLongPollingBot {

    private final SteamService steamService;
    private final SteamPortfolioService steamPortfolioService;
    private final Set<String> chatIds = new HashSet<>();
    private final TelegramBotConfig telegramBotConfig;

    @Override
    public String getBotUsername() {
        return telegramBotConfig.getBotUsername();
    }

    @Override
    public String getBotToken() {
        return telegramBotConfig.getBotToken();
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            String messageText = update.getMessage().getText();
            Long chatId = update.getMessage().getChatId();
            Long userId = update.getMessage().getChat().getId();
            chatIds.add(String.valueOf(chatId));
            log.info("Received message: {} from chatId: {}", messageText, chatId);

            if (messageText.startsWith("/")) {
                try {
                    handleCommand(chatId, messageText, userId);
                } catch (TelegramApiException e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }

    private void handleCommand(Long chatId, String fullMessage, Long userId) throws TelegramApiException {
        if (fullMessage == null || fullMessage.trim().isEmpty()) {
            sendMessage(chatId, "Пустое сообщение. Используйте /start для справки.");
            return;
        }

        String[] parts = fullMessage.trim().split("\\s+", 2);
        String command = parts[0].toLowerCase();
        String args = parts.length > 1 ? parts[1] : "";

        switch (command) {
            case "/start":
                sendStartMessage(chatId);
                break;

            case "/price":
                if (args.isEmpty()) {
                    sendMessage(chatId, "Укажите название айтема: /price <название>");
                } else {
                    checkPrice(chatId, args);
                }
                break;

            case "/inventory":
                if (args.isEmpty()) {
                    checkInventory(chatId, ""); // или дефолтный Steam ID, если нужно
                } else {
                    checkInventory(chatId, args); // args как Steam ID или vanity
                }
                break;

            case "/portfolio":
                checkPortfolio(chatId, userId);
                break;

            case "/track":
                if (args.isEmpty()) {
                    sendMessage(chatId, "Укажите Steam ID или vanity URL: /track <id/vanity>");
                } else {
                    trackAction(chatId, args, userId);
                }
                break;

            default:
                sendMessage(chatId, "Неизвестная команда: " + command + "\n\n" +
                        "Доступные команды:\n" +
                        "/start - справка по использованию\n" +
                        "/price <название> - проверить цену айтема\n" +
                        "/inventory [id/vanity] - просмотр инвентаря (опционально Steam ID)\n" +
                        "/portfolio - просмотр портфолио\n" +
                        "/track <id/vanity> - отслеживание юзера");
        }
    }

    private void sendStartMessage(Long chatId) {
        sendMessageWithPhoto(chatId,
                "\uD83E\uDD11\uD83E\uDD11\uD83E\uDD11\uD83E\uDD11\uD83E\uDD11\uD83E\uDD11\uD83E\uDD11\uD83E\uDD11\uD83E\uDD11\uD83E\uDD11\uD83E\uDD11\uD83E\uDD11 \n \n" +
                "WELCOME TO *DELETZ BOT* \n \n" +
                "\uD83E\uDDF1 Use /price <ItemName> to check item price on Steam Market \n" +
                "\uD83E\uDDEE Use /portfolio <SteamID> to track your steam inventory \n" +
                "\uD83D\uDCE6 Use /inventory <SteamID> to check total inventory value \n \n"+
                "\uD83D\uDCB8\uD83D\uDCB8\uD83D\uDCB8\uD83D\uDCB8\uD83D\uDCB8\uD83D\uDCB8\uD83D\uDCB8\uD83D\uDCB8\uD83D\uDCB8\uD83D\uDCB8\uD83D\uDCB8\uD83D\uDCB8",
                "img_start.png");
    }

    private void checkPrice(Long chatId, String messageText) {
        String itemName = messageText.replace("/price", "").trim();
        if (itemName.isEmpty()) {
            sendMessage(chatId, "⚠️Please provide valid an item name! Example: `Kilowatt Case`");
            return;
        }

        log.info("Sending request to steamService with {}", itemName);
        SteamItem steamItem = steamService.getItemValue(itemName);
        sendSteamItemPrice(steamItem, chatId);
    }

    private void checkInventory(Long chatId, String messageText) {
        String steamId = messageText.replace("/inventory", "").trim();
        if (steamId.isEmpty()) {
            sendMessage(chatId, "⚠️Please provide valid SteamID! Example: `76561198207609671`");
            return;
        }

        log.info("Sending request to steamService with {}", steamId);
        InventoryValueDto inventoryValue = steamService.getTotalInventoryPrice(steamId);
        sendTotalInventoryPrice(inventoryValue, chatId);
    }

    private void trackAction(Long chatId, String messageText, long userId) {
        String steamId = messageText.replace("/track", "").trim();
        if (steamId.isEmpty()) {
            sendMessage(chatId, "⚠️Please provide valid SteamID! Example: `76561198207609671`");
            return;
        }

        log.info("Sending request to steamService with {}", steamId);
        steamPortfolioService.trackInventory(steamId, userId);
        sendMessageWithPhoto(chatId, "📦 Portfolio for user *" + steamService.getSteamNameBySteamId(steamId) + "* is now tracking", "img_count2.png");
    }

    private void checkPortfolio(Long chatId, Long userId) {

        List<UserPortfolioDto> userPortfolioList =  steamPortfolioService.getUserPortfolio(userId);

        int differenceCounter = 0;
        StringBuilder message = new StringBuilder();

        for (UserPortfolioDto dto : userPortfolioList) {
            if (dto.getDifference() >= 0) {
                differenceCounter++;
            } else differenceCounter--;

            String header = "📦 Portfolio for user *" + dto.getSteamUsername() + "* \n";

            // Приведение к BigDecimal для точности
            BigDecimal initialPrice = BigDecimal.valueOf(dto.getInitialPrice());
            BigDecimal priceNow = BigDecimal.valueOf(dto.getPriceNow());
            BigDecimal difference = priceNow.subtract(initialPrice).setScale(2, RoundingMode.HALF_UP);

            // Процентное изменение
            BigDecimal percentage = BigDecimal.ZERO;
            if (initialPrice.compareTo(BigDecimal.ZERO) != 0) {
                percentage = difference.divide(initialPrice, 6, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100))
                        .setScale(1, RoundingMode.HALF_UP);
            }

            String body = "Cost: " + initialPrice.setScale(2, RoundingMode.HALF_UP) + " руб. | " +
                    "Price now: " + priceNow.setScale(2, RoundingMode.HALF_UP) + " руб. \n" +
                    "Difference: " + (difference.compareTo(BigDecimal.ZERO) >= 0 ? "+" : "") + difference + " руб. | " +
                    "%: " + (difference.compareTo(BigDecimal.ZERO) >= 0 ? "+" : "") + percentage + "%\n\n";

            message.append(header).append(body);
        }

        sendMessageWithPhoto(chatId, String.valueOf(message), differenceCounter >= 0 ? "img_2.png" : "img_2_loss.png");
    }

    public void sendSteamItemPrice(SteamItem steamItem, Long chatId) {
        if (steamItem == null || steamItem.getItemPrice() == null) {
            sendMessage(chatId, "⚠️ *Price data not available for this item.* Try another item or check later.");
            return;
        }

        String cleanedPrice = steamItem.getItemPrice().replace(" руб.", "");
        String messageText = String.format("*Item*: %s\n*Price*: %s руб.",
                steamItem.getItemName(), cleanedPrice);
        sendMessage(chatId, messageText);
    }

    public void sendTotalInventoryPrice(InventoryValueDto valueDto, Long chatId) {
        if (valueDto.getTotalPriceStr() == null || valueDto.getTotalPriceStr().isEmpty()) {
            sendMessage(chatId, "⚠️ Total price data not available.");
            return;
        }

        String header = "<b>💰 Total inventory price:</b> " + valueDto.getTotalPriceStr() + "\n\n"
                + "<b>📦 Inventory items:</b>\n\n";

        // HTML безопасный текст
        String body = valueDto.getInventoryComposition()
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");

        String tail = "\n\n<b>💰 And other items with less than 50 RUB total value:</b> ";

        SendMessage message = new SendMessage();
        message.setChatId(chatId);
        message.setText(header + body + tail);
        message.setParseMode("HTML");

        sendMessage(message);
    }

    private void sendMessage(Long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId);
        message.setText(text);
        message.setParseMode("Markdown");

        try {
            execute(message);
            log.info("Sent message to Telegram chat {}: {}", chatId, text);
        } catch (TelegramApiException e) {
            log.error("Failed to send message to Telegram chat {}: {}", chatId, e.getMessage());
        }
    }

    private void sendMessageWithPhoto(Long chatId, String text, String image) {
        SendPhoto msg = SendPhoto
                .builder()
                .chatId(chatId)
                .photo(new InputFile(new File(image)))
                .caption(text)
                .parseMode("Markdown")
                .build();
        try {
            execute(msg);
            log.info("Sent message to Telegram chat {}: {}", chatId, text);
        } catch (TelegramApiException e) {
            log.error("Failed to send message to Telegram chat {}: {}", chatId, e.getMessage());
        }
    }

    private void sendMessage(SendMessage message) {
        try {
            execute(message);
            log.info("Sent message to Telegram chat");
        } catch (TelegramApiException e) {
            log.error("Failed to send message to Telegram chat");
        }
    }
}