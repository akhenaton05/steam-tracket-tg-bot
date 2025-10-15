package ru.application.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.application.entity.InventoryValueHistory;

public interface SteamRepository extends JpaRepository<InventoryValueHistory, Long> {
}
