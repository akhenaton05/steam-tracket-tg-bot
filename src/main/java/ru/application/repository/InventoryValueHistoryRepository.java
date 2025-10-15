package ru.application.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.application.entity.InventoryValueHistory;

import java.util.List;

public interface InventoryValueHistoryRepository extends JpaRepository<InventoryValueHistory, Long> {

    List<InventoryValueHistory> findAllBySteamId(String steamId);
}
