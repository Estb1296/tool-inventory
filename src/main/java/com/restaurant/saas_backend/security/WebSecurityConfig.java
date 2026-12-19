package com.restaurant.saas_backend.security;

import com.restaurant.saas_backend.security.jwt.JWTFilter;
import com.restaurant.saas_backend.security.jwt.TokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true)
public class WebSecurityConfig {

    private final TokenProvider tokenProvider;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;


    public WebSecurityConfig(
            TokenProvider tokenProvider,
            JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint,
            JwtAccessDeniedHandler jwtAccessDeniedHandler
    ) {
        this.tokenProvider = tokenProvider;
        this.jwtAuthenticationEntryPoint = jwtAuthenticationEntryPoint;
        this.jwtAccessDeniedHandler = jwtAccessDeniedHandler;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${cors.allowed-origins}") List<String> allowedOrigins) {

        CorsConfiguration configuration = new CorsConfiguration();

        // Allowed frontend origins, read from application.properties / environment
        configuration.setAllowedOriginPatterns(allowedOrigins);

        // Allow standard REST HTTP methods
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));

        // Allow authentication & content headers
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Accept", "X-Tenant-ID"));

        // Expose headers so the frontend can read JWT tokens and tenant ID
        configuration.setExposedHeaders(List.of("Authorization", "X-Tenant-ID"));

        // Needed if the frontend sends cookies or Authorization headers with credentials
        configuration.setAllowCredentials(true);

        // Cache preflight responses for 1 hour to reduce OPTIONS requests
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // Disable CSRF for stateless REST APIs
                .csrf(AbstractHttpConfigurer::disable)

                // Enable CORS support using corsConfigurationSource bean above
                .cors(Customizer.withDefaults())

                // Define custom authentication & access denial entry points
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler))

                // Enforce stateless session management
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Configure HTTP request authorization rules
                .authorizeHttpRequests(auth -> auth
                        // 1. Preflight CORS requests
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

// 2. Open Public Endpoints (Auth, Swagger, Public Storefronts & Tenants)
                        .requestMatchers("/api/v1/auth/**", "/login", "/register").permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll() // TODO 3.3: disable in prod
                        .requestMatchers("/api/v1/public/**").permitAll()
                        .requestMatchers("/api/v1/admin/tenants/public/**").permitAll() // slug lookup only: LIVE tenants, never a list (2.6)

// Public / Onboarding endpoints
                        .requestMatchers("/api/v1/restaurants/onboard", "/api/v1/restaurants/check-email").permitAll() // TODO 2.4 / 3.3

// 3. Public Storefront & Menu Reads (store info, slug lookup, menu items, categories)
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/customer/restaurants/**",
                                "/api/v1/customer/menu/**",
                                "/api/v1/customer/categories/**",
                                "/api/v1/restaurants/**"
                        ).permitAll()

// 4. Guest Online Checkout & Payments (guest orders with just a name)
                        .requestMatchers(HttpMethod.POST, "/api/v1/customer/orders/online-checkout").permitAll()
                        .requestMatchers("/api/v1/customer/payments/**").permitAll()

// 5. Role-Based Endpoints (Requires Login). First match wins, so specific rules go first.
                        .requestMatchers("/api/v1/customer/**", "/api/v1/customers/**").hasRole("CUSTOMER")

// Staff work orders only; menu and category changes are owner-side
                        .requestMatchers("/api/v1/staff/menu-items/**", "/api/v1/staff/categories/**")
                        .hasAnyRole("RESTAURANT_ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/staff/**")
                        .hasAnyRole("STAFF", "RESTAURANT_ADMIN", "SUPER_ADMIN")

// Restaurant admins manage their own menu, categories and staff
                        .requestMatchers("/api/v1/admin/users/**").hasAnyRole("RESTAURANT_ADMIN", "SUPER_ADMIN")
                        .requestMatchers("/api/v1/employees/**").hasAnyRole("RESTAURANT_ADMIN", "SUPER_ADMIN")

// Everything else under /admin (tenants, orders, order-items): super admin only
                        .requestMatchers("/api/v1/admin/**").hasRole("SUPER_ADMIN")

// 6. Global Fallback
                        .anyRequest().authenticated())

                // Register JWT filter before standard authentication filter
                .addFilterBefore(new JWTFilter(tokenProvider), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}