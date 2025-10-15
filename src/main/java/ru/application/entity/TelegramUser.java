package ru.application.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Entity
@Data
@Table(name = "telegram_user")
public class TelegramUser {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToMany(mappedBy = "telegramUser", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TrackedUser> trackedUsers = new ArrayList<>();

    @Override
    public String toString() {
        return "TelegramUser{userId=" + userId + "}";
    }
}
