package com.restaurant.saas_backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "menu_item_sizes")
@Getter
@Setter
@NoArgsConstructor
public class MenuItemSize {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "menu_item_id", nullable = false)
    private MenuItem menuItem;

    @Column(nullable = false, length = 50)
    private String label; // store lowercase codes: "medium", "large"

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;
}
