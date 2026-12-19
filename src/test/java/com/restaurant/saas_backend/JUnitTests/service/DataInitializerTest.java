package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.config.DataInitializer;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataInitializerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RestaurantRepository restaurantRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private DataInitializer dataInitializer;

    private Restaurant existingRestaurant;

    @BeforeEach
    void setUp() {
        existingRestaurant = new Restaurant();
        existingRestaurant.setId(1L);
        existingRestaurant.setName("Default Restaurant");
        existingRestaurant.setEmail("info@defaultrestaurant.com");
    }

    @Test
    @DisplayName("Should initialize new restaurant, categories, and admin user when database is empty")
    void initDatabase_WhenDatabaseIsEmpty_ShouldSeedAllData() throws Exception {
        // Mock 1: Restaurant does not exist, so save and return newly created restaurant
        when(restaurantRepository.findById(1L)).thenReturn(Optional.empty());
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> {
            Restaurant r = invocation.getArgument(0);
            r.setId(1L);
            return r;
        });

        // Mock 2: Categories empty
        when(categoryRepository.count()).thenReturn(0L);

        // Mock 3: Admin does not exist
        when(userRepository.existsByRestaurantIdAndEmail(1L, "admin@saas.com")).thenReturn(false);
        when(passwordEncoder.encode("REDACTED")).thenReturn("encodedPassword123");

        // Execute runner
        CommandLineRunner runner = dataInitializer.initDatabase(
                userRepository, restaurantRepository, categoryRepository, passwordEncoder
        );
        runner.run();

        // Verify saves occurred
        verify(restaurantRepository, times(1)).save(any(Restaurant.class));
        verify(categoryRepository, times(1)).saveAll(anyList());
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    @DisplayName("Should skip creation of restaurant, categories, and admin user when all exist")
    void initDatabase_WhenAllDataAlreadyExists_ShouldSkipSeeding() throws Exception {
        // Mock 1: Restaurant already exists
        when(restaurantRepository.findById(1L)).thenReturn(Optional.of(existingRestaurant));

        // Mock 2: Categories already exist
        when(categoryRepository.count()).thenReturn(5L);

        // Mock 3: Admin already exists
        when(userRepository.existsByRestaurantIdAndEmail(1L, "admin@saas.com")).thenReturn(true);

        // Execute runner
        CommandLineRunner runner = dataInitializer.initDatabase(
                userRepository, restaurantRepository, categoryRepository, passwordEncoder
        );
        runner.run();

        // Verify no write operations were performed
        verify(restaurantRepository, never()).save(any());
        verify(categoryRepository, never()).saveAll(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should seed admin user when restaurant and categories exist but admin does not")
    void initDatabase_WhenOnlyAdminIsMissing_ShouldSeedAdminOnly() throws Exception {
        when(restaurantRepository.findById(1L)).thenReturn(Optional.of(existingRestaurant));
        when(categoryRepository.count()).thenReturn(2L);
        when(userRepository.existsByRestaurantIdAndEmail(1L, "admin@saas.com")).thenReturn(false);
        when(passwordEncoder.encode("REDACTED")).thenReturn("hashedPassword");

        CommandLineRunner runner = dataInitializer.initDatabase(
                userRepository, restaurantRepository, categoryRepository, passwordEncoder
        );
        runner.run();

        verify(restaurantRepository, never()).save(any());
        verify(categoryRepository, never()).saveAll(any());
        verify(userRepository, times(1)).save(any(User.class));
    }
}
