package ru.application.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Data
@Table(name = "tracked_user")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrackedUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "steam_name", nullable = false)
    private String steamName;

    @Column(name = "steam_id", nullable = false)
    private String steamId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "user_id", nullable = false)
    private TelegramUser telegramUser;

    @Override
    public String toString() {
        return "TrackedUser{steamId=" + steamId + ", steamName=" + steamName + "}";
    }
}

