package ru.application.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Builder
@Data
@Table(name = "portfolio")
@AllArgsConstructor
@NoArgsConstructor
public class InventoryValueHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "steam_id", nullable = false)
    private String steamId;

    @Column(name = "total_price", nullable = false)
    private Double totalPrice;

    @Column(name = "tracked_date")
    private LocalDate trackedDate;

    @Column(name = "inventory_composition")
    private String inventoryComposition;
}
