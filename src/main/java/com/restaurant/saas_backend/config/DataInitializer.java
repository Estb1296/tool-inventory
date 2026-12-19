package com.restaurant.saas_backend.config;

import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

@Configuration
@Profile("dev")
public class DataInitializer {

    @Value("${app.seed.admin-password:CHANGE_ME_ADMIN_PASSWORD}")
    private String superAdminPassword;

    @Value("${app.seed.store-admin-password:CHANGE_ME_STORE_PASSWORD}")
    private String storeAdminPassword;

    @Bean
    public CommandLineRunner initDatabase(
            UserRepository userRepository,
            RestaurantRepository restaurantRepository,
            CategoryRepository categoryRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {
            // 1. Ensure Default Restaurant Exists
            Restaurant restaurant = restaurantRepository.findById(1L)
                    .orElseGet(() -> {
                        Restaurant newRest = new Restaurant();
                        newRest.setName("Default Restaurant");
                        newRest.setEmail("info@defaultrestaurant.com");
                        return restaurantRepository.save(newRest);
                    });

            if (categoryRepository.count() == 0) {
                Category cat1 = new Category();
                cat1.setName("Appetizers");
                cat1.setDescription("Starters and small plates");
                cat1.setDisplayOrder(1);
                cat1.setRestaurant(restaurant);

                Category cat2 = new Category();
                cat2.setName("Entrees");
                cat2.setDescription("Main course dishes");
                cat2.setDisplayOrder(2);
                cat2.setRestaurant(restaurant);

                categoryRepository.saveAll(List.of(cat1, cat2));
                System.out.println("✅ Default Categories initialized for Restaurant ID: " + restaurant.getId());
            }

            // 2. Ensure Super Admin Exists (Global Check & Unbound Context)
            String adminEmail = "admin@saas.com";
            if (!userRepository.existsByEmail(adminEmail)) {
                User admin = new User();
                admin.setRestaurant(null); // Super Admin is global across all tenants
                admin.setEmail(adminEmail);
                admin.setPasswordHash(passwordEncoder.encode(superAdminPassword));
                admin.setFirstName("Super");
                admin.setLastName("Admin");
                admin.setRole(Role.ROLE_SUPER_ADMIN);
                admin.setActivated(true);

                userRepository.save(admin);
                System.out.println("✅ Static Super Admin User initialized: admin@saas.com");
            }

            // 3. Ensure Rooster Roo Restaurant & Store Admin Exist
            String roosterSlug = "rooster-roo";
            Restaurant roosterRoo = restaurantRepository.findBySlug(roosterSlug)
                    .orElseGet(() -> {
                        Restaurant newRest = new Restaurant();
                        newRest.setName("ROOSTER ROO");
                        newRest.setSlug(roosterSlug);
                        newRest.setEmail("contact@roosterroo.com");
                        newRest.setAddress("6501 Dalrock Rd #126, Rowlett, TX 75089");
                        newRest.setPhone("(945) 216-0198");
                        return restaurantRepository.save(newRest);
                    });

            String roosterAdminEmail = "roosteradmin@saas.com";
            if (!userRepository.existsByEmail(roosterAdminEmail)) {
                User roosterAdmin = new User();
                roosterAdmin.setRestaurant(roosterRoo); // Tied specifically to Rooster Roo
                roosterAdmin.setEmail(roosterAdminEmail);
                roosterAdmin.setPasswordHash(passwordEncoder.encode(storeAdminPassword));
                roosterAdmin.setFirstName("Rooster");
                roosterAdmin.setLastName("Owner");
                roosterAdmin.setRole(Role.ROLE_RESTAURANT_ADMIN); // Scoped strictly to their storefront
                roosterAdmin.setActivated(true);

                userRepository.save(roosterAdmin);
                System.out.println("✅ Rooster Roo Store Admin initialized: " + roosterAdminEmail);
            }

            // 4. Ensure Amora Cafe Restaurant & Store Admin Exist (Tenant #7)
            String amoraSlug = "amora-cafe";
            Restaurant amoraCafe = restaurantRepository.findBySlug(amoraSlug)
                    .orElseGet(() -> {
                        Restaurant newRest = new Restaurant();
                        newRest.setName("AMORA CAFE");
                        newRest.setSlug(amoraSlug);
                        newRest.setEmail("contact@amoracafe.com");
                        return restaurantRepository.save(newRest);
                    });

            if (categoryRepository.findByRestaurantId(amoraCafe.getId()).isEmpty()) {
                Category amoraCat1 = new Category();
                amoraCat1.setName("Signature Picks");
                amoraCat1.setDescription("House favorites and seasonal specials");
                amoraCat1.setDisplayOrder(1);
                amoraCat1.setRestaurant(amoraCafe);

                Category amoraCat2 = new Category();
                amoraCat2.setName("Espresso & Coffee");
                amoraCat2.setDescription("Handcrafted espresso and coffee drinks");
                amoraCat2.setDisplayOrder(2);
                amoraCat2.setRestaurant(amoraCafe);

                categoryRepository.saveAll(List.of(amoraCat1, amoraCat2));
                System.out.println("✅ Amora Cafe Categories initialized for Restaurant ID: " + amoraCafe.getId());
            }

            String amoraAdminEmail = "amoraadmin@saas.com";
            if (!userRepository.existsByEmail(amoraAdminEmail)) {
                User amoraAdmin = new User();
                amoraAdmin.setRestaurant(amoraCafe); // Tied specifically to Amora Cafe
                amoraAdmin.setEmail(amoraAdminEmail);
                amoraAdmin.setPasswordHash(passwordEncoder.encode(storeAdminPassword));
                amoraAdmin.setFirstName("Amora");
                amoraAdmin.setLastName("Owner");
                amoraAdmin.setRole(Role.ROLE_RESTAURANT_ADMIN); // Scoped strictly to their storefront
                amoraAdmin.setActivated(true);

                userRepository.save(amoraAdmin);
                System.out.println("✅ Amora Cafe Store Admin initialized: " + amoraAdminEmail);
            }
        };
    }
}