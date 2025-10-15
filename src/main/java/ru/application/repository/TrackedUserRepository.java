package ru.application.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.application.entity.TrackedUser;

import java.util.Optional;

public interface TrackedUserRepository extends JpaRepository<TrackedUser, Long> {

    Optional<TrackedUser> findBySteamId(String steamId);
}

