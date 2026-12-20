package com.restaurant.saas_backend.dto;

import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {
    private Long id;
    private String employeeNumber;
    private String badgeNumber;
    private String email;
    private String firstName;
    private String lastName;
    private String phone;
    private Role role;
    private boolean activated;

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmployeeNumber(),
                user.getBadgeNumber(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhone(),
                user.getRole(),
                user.isActivated()
        );
    }
}