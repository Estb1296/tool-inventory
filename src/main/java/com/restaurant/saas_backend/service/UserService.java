package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.dto.CreateEmployeeRequest;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class UserService {

    private static final Pattern ID_PATTERN = Pattern.compile("^[A-Z0-9-]{3,20}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // Add to UserService fields & constructor (or use Instant.now() if you prefer fewer params)
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final java.time.Duration LOCK_DURATION = java.time.Duration.ofMinutes(15);

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ---------- Reads ----------

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public User getUserById(Long userId) {
        validateId(userId, "User ID");
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
    }

    @Transactional(readOnly = true)
    public User getUserByEmployeeNumber(String employeeNumber) {
        String number = normalizeEmployeeNumber(employeeNumber);
        return userRepository.findByEmployeeNumber(number)
                .orElseThrow(() -> new ResourceNotFoundException("User not found for employee number: " + number));
    }

    /** Used by the check-out scan: badge in, user out. */
    @Transactional(readOnly = true)
    public User getUserByBadge(String badgeNumber) {
        String badge = normalizeBadge(badgeNumber);
        if (badge == null) {
            throw new InvalidInputException("Badge number cannot be empty");
        }
        return userRepository.findByBadgeNumber(badge)
                .orElseThrow(() -> new ResourceNotFoundException("User not found for badge: " + badge));
    }

    public boolean existsByEmployeeNumber(String employeeNumber) {
        if (employeeNumber == null || employeeNumber.isBlank()) {
            return false;
        }
        try {
            return userRepository.existsByEmployeeNumber(normalizeEmployeeNumber(employeeNumber));
        } catch (InvalidInputException e) {
            return false;
        }
    }

    // ---------- Create ----------

    /** The passwordHash field carries the RAW password in; it is hashed here. */
    @Transactional
    public User createUser(User user) {
        if (user == null) {
            throw new InvalidInputException("User cannot be null");
        }

        String employeeNumber = normalizeEmployeeNumber(user.getEmployeeNumber());
        String badge = normalizeBadge(user.getBadgeNumber());
        String email = normalizeEmail(user.getEmail());
        requireName(user.getFirstName(), "First name");
        requireName(user.getLastName(), "Last name");
        validatePassword(user.getPasswordHash());

        if (user.getRole() == null) {
            user.setRole(Role.ROLE_EMPLOYEE);
        }
        if (Role.ROLE_ADMIN.equals(user.getRole()) && email == null) {
            throw new InvalidInputException("Admin accounts require an email address");
        }

        if (userRepository.existsByEmployeeNumber(employeeNumber)) {
            throw new InvalidInputException("Employee number already exists: " + employeeNumber);
        }
        if (badge != null && userRepository.existsByBadgeNumber(badge)) {
            throw new InvalidInputException("Badge number is already assigned: " + badge);
        }
        if (email != null && userRepository.existsByEmail(email)) {
            throw new InvalidInputException("Email is already in use: " + email);
        }

        user.setEmployeeNumber(employeeNumber);
        user.setBadgeNumber(badge);
        user.setEmail(email);
        user.setFirstName(user.getFirstName().trim());
        user.setLastName(user.getLastName().trim());
        user.setPasswordHash(passwordEncoder.encode(user.getPasswordHash()));

        return userRepository.save(user);
    }

    /**
     * Creates a regular employee account. The role is always {@code ROLE_EMPLOYEE}.
     *
     * @param request the new employee's details
     * @return the saved user
     * @throws InvalidInputException if the request is null, a field is invalid, or the
     *                               employee number, badge or email is already in use
     */
    @Transactional
    public User createEmployee(CreateEmployeeRequest request) {
        return createFromRequest(request, Role.ROLE_EMPLOYEE);
    }

    /**
     * Creates an admin account. The role is always {@code ROLE_ADMIN}, and
     * {@link #createUser} rejects it unless an email address is provided.
     *
     * @param request the new admin's details, including an email
     * @return the saved user
     * @throws InvalidInputException if the request is null, a field is invalid, the email is
     *                               missing, or the employee number, badge or email is already in use
     */
    @Transactional
    public User createAdmin(CreateEmployeeRequest request) {
        return createFromRequest(request, Role.ROLE_ADMIN);
    }

    /**
     * Shared by {@link #createEmployee} and {@link #createAdmin}: copies the request into a
     * new {@link User} with the given role, then hands it to {@link #createUser}, which does
     * all validation, duplicate checks and password hashing.
     */
    private User createFromRequest(CreateEmployeeRequest request, Role role) {
        if (request == null) {
            throw new InvalidInputException("Account creation request cannot be null");
        }

        User user = new User();
        user.setEmployeeNumber(request.getEmployeeNumber());
        user.setBadgeNumber(request.getBadgeNumber());
        user.setEmail(request.getEmail());
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
        user.setPasswordHash(request.getPassword()); // raw; hashed in createUser
        user.setActivated(true);
        user.setRole(role);

        return createUser(user);
    }

    // ---------- Authentication ----------

    public boolean verifyPassword(String rawPassword, String hashedPassword) {
        return rawPassword != null && hashedPassword != null
                && passwordEncoder.matches(rawPassword, hashedPassword);
    }

    /** Returns the user on success, or null for any failure (no hint about which part was wrong). */
    @Transactional(readOnly = true)
    public User authenticate(String employeeNumber, String password) {
        if (employeeNumber == null || employeeNumber.trim().isEmpty() || password == null) {
            return null;
        }

        String number;
        try {
            number = normalizeEmployeeNumber(employeeNumber);
        } catch (InvalidInputException e) {
            return null;
        }

        return userRepository.findByEmployeeNumber(number)
                .filter(User::isActivated)
                .filter(u -> verifyPassword(password, u.getPasswordHash()))
                .orElse(null);
    }

    /** Same rules as authenticate(), but the user is found by badge number. */
    @Transactional(readOnly = true)
    public User authenticateByBadge(String badgeNumber, String password) {
        if (badgeNumber == null || badgeNumber.trim().isEmpty() || password == null) {
            return null;
        }

        String badge;
        try {
            badge = normalizeBadge(badgeNumber);
        } catch (InvalidInputException e) {
            return null;
        }
        if (badge == null) {
            return null;
        }

        return userRepository.findByBadgeNumber(badge)
                .filter(User::isActivated)
                .filter(u -> verifyPassword(password, u.getPasswordHash()))
                .orElse(null);
    }

    // ---------- Update / deactivate ----------

    @Transactional
    public User updateUser(User user) {
        if (user == null || user.getId() == null) {
            throw new InvalidInputException("User ID is required for update operations");
        }

        User existing = getUserById(user.getId());

        // The employee number is deliberately not updatable (it matches Epicor/HR).
        if (user.getFirstName() != null) {
            requireName(user.getFirstName(), "First name");
            existing.setFirstName(user.getFirstName().trim());
        }
        if (user.getLastName() != null) {
            requireName(user.getLastName(), "Last name");
            existing.setLastName(user.getLastName().trim());
        }
        if (user.getPhone() != null) {
            existing.setPhone(user.getPhone().trim());
        }

        // A badge can be replaced when it is lost or reissued.
        String newBadge = normalizeBadge(user.getBadgeNumber());
        if (newBadge != null && !newBadge.equals(existing.getBadgeNumber())) {
            if (userRepository.existsByBadgeNumber(newBadge)) {
                throw new InvalidInputException("Badge number is already assigned: " + newBadge);
            }
            existing.setBadgeNumber(newBadge);
        }

        String newEmail = normalizeEmail(user.getEmail());
        if (newEmail != null && !newEmail.equals(existing.getEmail())) {
            if (userRepository.existsByEmail(newEmail)) {
                throw new InvalidInputException("Email is already in use: " + newEmail);
            }
            existing.setEmail(newEmail);
        }

        if (user.getPasswordHash() != null && !user.getPasswordHash().isBlank()) {
            validatePassword(user.getPasswordHash());
            existing.setPasswordHash(passwordEncoder.encode(user.getPasswordHash()));
        }

        return userRepository.save(existing);
    }

    /** Deactivate instead of delete, so past check-outs keep their user in the audit history. */
    @Transactional
    public void deactivateUser(Long userId) {
        User user = getUserById(userId);
        user.setActivated(false);
        userRepository.save(user);
    }

    @Transactional
    public void reactivateUser(Long userId) {
        User user = getUserById(userId);
        user.setActivated(true);
        userRepository.save(user);
    }

    // ---------- Helpers ----------

    private void validateId(Long id, String name) {
        if (id == null || id <= 0) {
            throw new InvalidInputException(name + " must be a positive number");
        }
    }

    private String normalizeEmployeeNumber(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidInputException("Employee number cannot be empty");
        }
        String number = value.trim().toUpperCase();
        if (!ID_PATTERN.matcher(number).matches()) {
            throw new InvalidInputException("Employee number must be 3-20 letters, numbers, or dashes");
        }
        return number;
    }

    /** Badge is optional: blank or null returns null. */
    private String normalizeBadge(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String badge = value.trim().toUpperCase();
        if (!ID_PATTERN.matcher(badge).matches()) {
            throw new InvalidInputException("Badge number must be 3-20 letters, numbers, or dashes");
        }
        return badge;
    }

    /** Email is optional: blank or null returns null. */
    private String normalizeEmail(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String email = value.trim().toLowerCase();
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new InvalidInputException("Email address is not valid");
        }
        return email;
    }

    private void requireName(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidInputException(label + " cannot be empty");
        }
    }

    private void validatePassword(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new InvalidInputException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
    }
    @Transactional
    public void recordFailedLogin(Long userId) {
        User user = getUserById(userId);
        java.time.Instant now = java.time.Instant.now();

        // If a previous lock already expired, start fresh from 1 failed attempt
        if (user.getLockedUntil() != null && !now.isBefore(user.getLockedUntil())) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
        }

        user.recordFailedLogin(now, MAX_FAILED_ATTEMPTS, LOCK_DURATION);
        userRepository.save(user);
    }

    @Transactional
    public void clearLoginFailures(Long userId) {
        User user = getUserById(userId);
        if (user.getFailedLoginAttempts() != 0 || user.getLockedUntil() != null) {
            user.resetLoginFailures();
            userRepository.save(user);
        }
}
    @Transactional(readOnly = true)
    public User findActiveByEmployeeNumberOrNull(String employeeNumber) {
        if (employeeNumber == null || employeeNumber.isBlank()) {
            return null;
        }
        try {
            return userRepository.findByEmployeeNumber(normalizeEmployeeNumber(employeeNumber))
                    .filter(User::isActivated)
                    .orElse(null);
        } catch (InvalidInputException e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public User findActiveByBadgeOrNull(String badgeNumber) {
        String badge;
        try {
            badge = normalizeBadge(badgeNumber);
        } catch (InvalidInputException e) {
            return null;
        }
        if (badge == null) {
            return null;
        }
        return userRepository.findByBadgeNumber(badge)
                .filter(User::isActivated)
                .orElse(null);
    }
    /** True if an active account exists for this employee number. Used by JWTFilter on every request. */
    @Transactional(readOnly = true)
    public boolean isActiveEmployeeNumber(String employeeNumber) {
        return findActiveByEmployeeNumberOrNull(employeeNumber) != null;
    }
}