package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.dto.CreateEmployeeRequest;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RestaurantService restaurantService;
    private final RestaurantRepository restaurantRepository;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       RestaurantService restaurantService,
                       RestaurantRepository restaurantRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.restaurantService = restaurantService;
        this.restaurantRepository = restaurantRepository;
    }

    public List<User> getAllByRestaurant(Long restaurantId) {
        validateId(restaurantId, "Restaurant ID");
        return userRepository.findByRestaurantId(restaurantId);
    }

    public User getUserById(Long userId) {
        validateId(userId, "User ID");
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
    }

    public User getUserByEmail(Long restaurantId, String email) {
        validateId(restaurantId, "Restaurant ID");
        String normalizedEmail = normalizeEmail(email);
        return userRepository.findByRestaurantIdAndEmail(restaurantId, normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found for email: " + email));
    }

    public User getUserByEmail(String email) {
        String normalizedEmail = normalizeEmail(email);
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found for email: " + email));
    }

    public boolean existsByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }
        return userRepository.existsByEmail(normalizeEmail(email));
    }

    @Transactional
    public User createUser(User user) {
        if (user == null || user.getRestaurant() == null) {
            throw new InvalidInputException("User must be associated with a valid restaurant tenant");
        }

        String normalizedEmail = normalizeEmail(user.getEmail());

        if (existsByEmail(normalizedEmail)) {
            throw new InvalidInputException("User with this email already exists: " + normalizedEmail);
        }

        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(user.getPasswordHash()));

        return userRepository.save(user);
    }

    public boolean verifyPassword(String rawPassword, String hashedPassword) {
        return passwordEncoder.matches(rawPassword, hashedPassword);
    }

    @Transactional(readOnly = true)
    public User authenticate(Long restaurantId, String email, String password) {
        if (email == null || email.trim().isEmpty() || password == null) {
            return null;
        }

        try {
            User user = getUserByEmail(email);

            if (!verifyPassword(password, user.getPasswordHash())) {
                return null;
            }

            // 1. SUPER ADMIN BYPASS: Allowed to log in without a restaurant context
            if (Role.ROLE_SUPER_ADMIN.equals(user.getRole())) {
                return user;
            }

            // 2. TENANT GUARD: All other roles (OWNER, MANAGER, STAFF) require a valid restaurant context
            if (restaurantId == null || restaurantId <= 0) {
                throw new InvalidInputException("Restaurant ID is required for tenant accounts");
            }

            Restaurant userRestaurant = user.getRestaurant();
            if (userRestaurant == null || !restaurantId.equals(userRestaurant.getId())) {
                return null; // Tenant mismatch or missing restaurant binding
            }

            return user;

        } catch (ResourceNotFoundException e) {
            return null; // Prevent account enumeration
        }
    }

    @Transactional
    public User updateUser(User user) {
        if (user == null || user.getId() == null) {
            throw new InvalidInputException("User ID is required for update operations");
        }

        User existingUser = getUserById(user.getId());

        if (user.getFirstName() != null) existingUser.setFirstName(user.getFirstName());
        if (user.getLastName() != null) existingUser.setLastName(user.getLastName());
        if (user.getPhone() != null) existingUser.setPhone(user.getPhone());

        // Re-hash password only when a new value is passed
        if (user.getPasswordHash() != null && !user.getPasswordHash().isBlank()) {
            existingUser.setPasswordHash(passwordEncoder.encode(user.getPasswordHash()));
        }

        return userRepository.save(existingUser);
    }

    @Transactional
    public void deleteUser(Long userId) {
        User user = getUserById(userId);
        userRepository.delete(user);
    }

    @Transactional
    public User createEmployeeForCurrentTenant(CreateEmployeeRequest request) {
        if (request == null) {
            throw new InvalidInputException("Employee creation request cannot be null");
        }

        Long tenantId = restaurantService.getCurrentUserRestaurantId();
        Restaurant tenant = restaurantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant tenant not found with id: " + tenantId));

        String sanitizedEmail = normalizeEmail(request.getEmail());
        if (userRepository.existsByEmail(sanitizedEmail)) {
            throw new InvalidInputException("User with email already exists: " + sanitizedEmail);
        }

        User employee = new User();
        employee.setRestaurant(tenant);
        employee.setEmail(sanitizedEmail);
        employee.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        employee.setFirstName(request.getFirstName() != null ? request.getFirstName().trim() : null);
        employee.setLastName(request.getLastName() != null ? request.getLastName().trim() : null);
        employee.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
        employee.setActivated(true);
        employee.setRole(Role.ROLE_STAFF);

        return userRepository.save(employee);
    }

    // Helper validation methods
    private void validateId(Long id, String name) {
        if (id == null || id <= 0) {
            throw new InvalidInputException(name + " must be a positive number");
        }
    }

    private String normalizeEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new InvalidInputException("Email cannot be empty");
        }
        return email.trim().toLowerCase();
    }
}