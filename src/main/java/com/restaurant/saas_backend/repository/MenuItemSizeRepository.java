package com.restaurant.saas_backend.repository;

import com.restaurant.saas_backend.model.MenuItemSize;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MenuItemSizeRepository extends JpaRepository<MenuItemSize, Long> {
    Optional<MenuItemSize> findByMenuItemIdAndLabel(Long menuItemId, String label);
}