package ru.application.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.application.entity.TelegramUser;

public interface TelegramUserRepository extends JpaRepository<TelegramUser, Long> {

}
