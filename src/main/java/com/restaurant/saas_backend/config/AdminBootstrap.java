package com.restaurant.saas_backend.config;

import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.service.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements CommandLineRunner {

    private final UserRepository userRepository;
    private final UserService userService;

    @Value("${BOOTSTRAP_ADMIN_EMPLOYEE_NUMBER:}") private String employeeNumber;
    @Value("${BOOTSTRAP_ADMIN_EMAIL:}")           private String email;
    @Value("${BOOTSTRAP_ADMIN_PASSWORD:}")        private String password;
    @Value("${BOOTSTRAP_ADMIN_FIRST_NAME:System}") private String firstName;
    @Value("${BOOTSTRAP_ADMIN_LAST_NAME:Admin}")   private String lastName;

    public AdminBootstrap(UserRepository userRepository, UserService userService) {
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0 || employeeNumber.isBlank() || password.isBlank()) {
            return;
        }
        User admin = new User();
        admin.setEmployeeNumber(employeeNumber);
        admin.setEmail(email);
        admin.setPasswordHash(password); // raw; hashed in createUser
        admin.setFirstName(firstName);
        admin.setLastName(lastName);
        admin.setRole(Role.ROLE_ADMIN);
        userService.createUser(admin);
    }
}
