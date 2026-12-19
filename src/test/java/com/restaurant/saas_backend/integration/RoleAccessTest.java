package com.restaurant.saas_backend.integration;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class RoleAccessTest {

    @Autowired
    private MockMvc mockMvc;

    /**
     * allowed = true  -> the request must get past security (anything except 401/403;
     *                    a 200, 400, 404 or even 500 from the controller is fine here)
     * allowed = false -> the request must be rejected with 401 or 403
     * Paths use id 999 on purpose: security rejects before the controller looks anything up.
     */
    @ParameterizedTest(name = "{0} {1} {2} -> allowed={3}")
    @CsvSource({
            // Restaurant admin: own menu/categories/staff yes, tenants and other admin areas no
            "RESTAURANT_ADMIN, GET,  /api/v1/admin/menu-items/restaurant/999, false",
            "RESTAURANT_ADMIN, GET,  /api/v1/admin/categories/restaurant/999, false",
            "RESTAURANT_ADMIN, GET,  /api/v1/admin/tenants,                   false",
            "RESTAURANT_ADMIN, GET,  /api/v1/admin/orders,                    false",
            "RESTAURANT_ADMIN, GET,  /api/v1/admin/users,                     true",
            "RESTAURANT_ADMIN, GET,  /api/v1/staff/orders,                    true",
            "RESTAURANT_ADMIN, POST, /api/v1/staff/menu-items,                true",
            "RESTAURANT_ADMIN, POST, /api/v1/staff/categories,                true",

            // Staff: orders only, no menu or category changes
            "STAFF, GET,  /api/v1/staff/orders,      true",
            "STAFF, POST, /api/v1/staff/menu-items,  false",
            "STAFF, POST, /api/v1/staff/categories,  false",
            "STAFF, GET,  /api/v1/admin/users,       false",
            "STAFF, GET,  /api/v1/admin/tenants,     false",

            // Customer
            "CUSTOMER, GET, /api/v1/customers/me,  true",
            "CUSTOMER, GET, /api/v1/staff/orders,  false",
            "CUSTOMER, GET, /api/v1/admin/users,   false",

            // Super admin: everything
            "SUPER_ADMIN, GET, /api/v1/admin/tenants,                    true",
            "SUPER_ADMIN, GET, /api/v1/admin/menu-items/restaurant/999,  true",
            "SUPER_ADMIN, GET, /api/v1/admin/users,                      true",
            "SUPER_ADMIN, GET, /api/v1/staff/orders,                     true",

            // Not logged in
            "ANON, GET, /api/v1/admin/tenants,                false",
            "ANON, GET, /api/v1/staff/orders,                 false",
            "ANON, GET, /api/v1/public/restaurants/6/menu-items, true"
    })
    void roleMatrix(String role, String method, String path, boolean allowed) throws Exception {
        MockHttpServletRequestBuilder req = request(HttpMethod.valueOf(method), path)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");

        if (!"ANON".equals(role)) {
            // roles("X") gives the authority ROLE_X, the same format your tokens use
            req = req.with(user("test-" + role.toLowerCase()).roles(role));
        }

        int status = mockMvc.perform(req).andReturn().getResponse().getStatus();
        boolean denied = status == 401 || status == 403;

        assertEquals(!allowed, denied,
                role + " " + method + " " + path + " returned " + status
                        + (allowed ? " but should have been allowed" : " but should have been denied"));
    }
}