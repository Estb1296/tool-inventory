package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.MenuItem;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.MenuItemRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.SecurityUtils;
import com.restaurant.saas_backend.service.MenuItemService;
import com.restaurant.saas_backend.service.RestaurantService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MenuItemServiceTest {

    @Mock
    private MenuItemRepository menuItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RestaurantRepository restaurantRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private RestaurantService restaurantService;

    @InjectMocks
    private MenuItemService menuItemService;

    private MockedStatic<SecurityUtils> mockedSecurityUtils;

    private Restaurant mockRestaurant;
    private Category mockCategory;
    private MenuItem mockMenuItem;
    private User mockStaffUser;
    private final Long tenantId = 1L;

    @BeforeEach
    void setUp() {
        mockedSecurityUtils = mockStatic(SecurityUtils.class);

        mockRestaurant = new Restaurant();
        mockRestaurant.setId(tenantId);
        mockRestaurant.setName("Burger Hub");

        mockCategory = new Category();
        mockCategory.setId(10L);
        mockCategory.setName("Entrees");
        mockCategory.setRestaurant(mockRestaurant);

        mockMenuItem = new MenuItem();
        mockMenuItem.setId(100L);
        mockMenuItem.setName("Cheeseburger");
        mockMenuItem.setDescription("Juicy beef patty");
        mockMenuItem.setPrice(BigDecimal.valueOf(9.99));
        mockMenuItem.setAvailable(true);
        mockMenuItem.setRestaurant(mockRestaurant);
        mockMenuItem.setCategory(mockCategory);

        mockStaffUser = new User();
        mockStaffUser.setId(5L);
        mockStaffUser.setEmail("staff@burgerhub.com");
        mockStaffUser.setRestaurant(mockRestaurant);
    }

    @AfterEach
    void tearDown() {
        mockedSecurityUtils.close();
    }

    private void mockAuthenticatedUser(User user) {
        mockedSecurityUtils.when(SecurityUtils::getCurrentUsername).thenReturn(Optional.of(user.getEmail()));
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }

    // ==========================================
    // IMPLICIT TENANT READ TESTS
    // ==========================================

    @Nested
    @DisplayName("Implicit Tenant (Staff Dashboard) Reads")
    class ImplicitTenantReadTests {

        @Test
        @DisplayName("getMenuItemsForCurrentRestaurant - Success")
        void getMenuItemsForCurrentRestaurant_Success() {
            mockAuthenticatedUser(mockStaffUser);
            when(menuItemRepository.findByRestaurantId(tenantId)).thenReturn(List.of(mockMenuItem));

            List<MenuItem> items = menuItemService.getMenuItemsForCurrentRestaurant();

            assertEquals(1, items.size());
            assertEquals("Cheeseburger", items.getFirst().getName());
            verify(menuItemRepository).findByRestaurantId(tenantId);
        }

        @Test
        @DisplayName("getMenuItemsForCurrentRestaurantByCategory - Success")
        void getMenuItemsForCurrentRestaurantByCategory_Success() {
            mockAuthenticatedUser(mockStaffUser);
            when(menuItemRepository.findByRestaurantIdAndCategoryId(tenantId, 10L)).thenReturn(List.of(mockMenuItem));

            List<MenuItem> items = menuItemService.getMenuItemsForCurrentRestaurantByCategory(10L);

            assertEquals(1, items.size());
            verify(menuItemRepository).findByRestaurantIdAndCategoryId(tenantId, 10L);
        }

        @Test
        @DisplayName("getMenuItemsForCurrentRestaurantByCategory - Throws InvalidInputException on invalid categoryId")
        void getMenuItemsForCurrentRestaurantByCategory_InvalidCategory_ThrowsException() {
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getMenuItemsForCurrentRestaurantByCategory(0L));
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getMenuItemsForCurrentRestaurantByCategory(null));
        }

        @Test
        @DisplayName("getAvailableMenuItemsForCurrentRestaurant - Success")
        void getAvailableMenuItemsForCurrentRestaurant_Success() {
            mockAuthenticatedUser(mockStaffUser);
            when(menuItemRepository.findByRestaurantIdAndAvailableTrue(tenantId)).thenReturn(List.of(mockMenuItem));

            List<MenuItem> items = menuItemService.getAvailableMenuItemsForCurrentRestaurant();

            assertEquals(1, items.size());
            verify(menuItemRepository).findByRestaurantIdAndAvailableTrue(tenantId);
        }
    }

    // ==========================================
    // EXPLICIT TENANT READ TESTS
    // ==========================================

    @Nested
    @DisplayName("Explicit Tenant Reads")
    class ExplicitTenantReadTests {

        @Test
        @DisplayName("getMenuItemsByRestaurant - Same Tenant Success")
        void getMenuItemsByRestaurant_Success() {
            mockAuthenticatedUser(mockStaffUser);
            when(menuItemRepository.findByRestaurantId(tenantId)).thenReturn(List.of(mockMenuItem));

            List<MenuItem> items = menuItemService.getMenuItemsByRestaurant(tenantId);

            assertEquals(1, items.size());
        }

        @Test
        @DisplayName("getMenuItemsByRestaurant - Cross Tenant Throws AccessDeniedException")
        void getMenuItemsByRestaurant_CrossTenant_ThrowsException() {
            mockAuthenticatedUser(mockStaffUser); // Tenant 1L

            assertThrows(AccessDeniedException.class,
                    () -> menuItemService.getMenuItemsByRestaurant(2L));
        }

        @Test
        @DisplayName("getAvailableMenuItemsByRestaurant - Public Storefront Access (No Auth Check)")
        void getAvailableMenuItemsByRestaurant_PublicAccess_Success() {
            when(menuItemRepository.findByRestaurantIdAndAvailableTrue(tenantId)).thenReturn(List.of(mockMenuItem));

            List<MenuItem> items = menuItemService.getAvailableMenuItemsByRestaurant(tenantId);

            assertEquals(1, items.size());
            verify(menuItemRepository).findByRestaurantIdAndAvailableTrue(tenantId);
        }

        @Test
        @DisplayName("getMenuItemById - Success")
        void getMenuItemById_Success() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);
            when(menuItemRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.of(mockMenuItem));

            MenuItem found = menuItemService.getMenuItemById(100L);

            assertNotNull(found);
            assertEquals(100L, found.getId());
        }

        @Test
        @DisplayName("getMenuItemById - Cross Tenant Throws ResourceNotFoundException (Hides existence)")
        void getMenuItemById_CrossTenant_ThrowsException() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);
            // Item 100L is requested under tenant 1L, but database query scopes by tenant and returns empty
            when(menuItemRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () -> menuItemService.getMenuItemById(100L));
        }
    }

    // ==========================================
    // C.R.U.D. OPERATIONS TESTS
    // ==========================================

    @Nested
    @DisplayName("C.R.U.D. Operations")
    class CrudOperationsTests {

        @Test
        @DisplayName("createMenuItemForCurrentRestaurant - Success")
        void createMenuItem_Success() {
            mockAuthenticatedUser(mockStaffUser);

            MenuItem payload = new MenuItem();
            payload.setName("Bacon Burger");
            payload.setPrice(BigDecimal.valueOf(11.99));
            payload.setCategory(mockCategory);

            when(restaurantRepository.findById(tenantId)).thenReturn(Optional.of(mockRestaurant));
            when(categoryRepository.findById(10L)).thenReturn(Optional.of(mockCategory));
            when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));

            MenuItem created = menuItemService.createMenuItemForCurrentRestaurant(payload);

            assertNotNull(created);
            assertEquals("Bacon Burger", created.getName());
            assertEquals(mockRestaurant, created.getRestaurant());
            assertEquals(mockCategory, created.getCategory());
            verify(menuItemRepository).save(payload);
        }

        @Test
        @DisplayName("createMenuItemForCurrentRestaurant - Category belongs to another tenant throws AccessDeniedException")
        void createMenuItem_CrossTenantCategory_ThrowsException() {
            mockAuthenticatedUser(mockStaffUser);

            Restaurant otherRestaurant = new Restaurant();
            otherRestaurant.setId(2L);

            Category otherCategory = new Category();
            otherCategory.setId(99L);
            otherCategory.setRestaurant(otherRestaurant);

            MenuItem payload = new MenuItem();
            payload.setName("Invalid Item");
            payload.setPrice(BigDecimal.valueOf(5.00));
            payload.setCategory(otherCategory);

            when(restaurantRepository.findById(tenantId)).thenReturn(Optional.of(mockRestaurant));
            when(categoryRepository.findById(99L)).thenReturn(Optional.of(otherCategory));

            assertThrows(AccessDeniedException.class,
                    () -> menuItemService.createMenuItemForCurrentRestaurant(payload));
            verify(menuItemRepository, never()).save(any());
        }

        @Test
        @DisplayName("createMenuItemForCurrentRestaurant - Throws InvalidInputException on negative price")
        void createMenuItem_NegativePrice_ThrowsException() {
            MenuItem payload = new MenuItem();
            payload.setName("Burger");
            payload.setPrice(BigDecimal.valueOf(-1.00));

            assertThrows(InvalidInputException.class,
                    () -> menuItemService.createMenuItemForCurrentRestaurant(payload));
        }

        @Test
        @DisplayName("updateMenuItem - Success")
        void updateMenuItem_Success() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);

            MenuItem updateDetails = new MenuItem();
            updateDetails.setName("Updated Cheeseburger");
            updateDetails.setDescription("Extra cheese");
            updateDetails.setPrice(BigDecimal.valueOf(10.99));
            updateDetails.setAvailable(false);

            when(menuItemRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.of(mockMenuItem));
            when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));

            MenuItem updated = menuItemService.updateMenuItem(100L, updateDetails);

            assertEquals("Updated Cheeseburger", updated.getName());
            assertEquals("Extra cheese", updated.getDescription());
            assertEquals(BigDecimal.valueOf(10.99), updated.getPrice());
            assertFalse(updated.getAvailable());
            verify(menuItemRepository).save(mockMenuItem);
        }

        @Test
        @DisplayName("updateMenuItem - Cross tenant update throws ResourceNotFoundException")
        void updateMenuItem_CrossTenant_ThrowsException() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);

            MenuItem updateDetails = new MenuItem();
            updateDetails.setName("Updated Name");
            updateDetails.setPrice(BigDecimal.valueOf(12.00));

            when(menuItemRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class,
                    () -> menuItemService.updateMenuItem(100L, updateDetails));
            verify(menuItemRepository, never()).save(any());
        }

        @Test
        @DisplayName("deleteMenuItem - Success")
        void deleteMenuItem_Success() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);
            when(menuItemRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.of(mockMenuItem));

            menuItemService.deleteMenuItem(100L);

            verify(menuItemRepository).delete(mockMenuItem);
        }

        @Test
        @DisplayName("deleteMenuItem - Cross tenant delete throws ResourceNotFoundException")
        void deleteMenuItem_CrossTenant_ThrowsException() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);
            when(menuItemRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () -> menuItemService.deleteMenuItem(100L));
            verify(menuItemRepository, never()).delete(any());
        }
    }
    // ==========================================
    // SECURITY & AUTHENTICATION HELPER EDGE CASES
    // ==========================================

    @Nested
    @DisplayName("Authentication Helper Edge Cases")
    class AuthenticationHelperEdgeCases {

        @Test
        @DisplayName("getCurrentAuthenticatedUser - Throws IllegalStateException when SecurityContext has no username")
        void getCurrentAuthenticatedUser_NoUsernameInContext_ThrowsException() {
            mockedSecurityUtils.when(SecurityUtils::getCurrentUsername).thenReturn(Optional.empty());

            assertThrows(IllegalStateException.class, () -> menuItemService.getMenuItemsForCurrentRestaurant());
        }

        @Test
        @DisplayName("getCurrentAuthenticatedUser - Throws ResourceNotFoundException when user missing from DB")
        void getCurrentAuthenticatedUser_UserNotFoundInDb_ThrowsException() {
            mockedSecurityUtils.when(SecurityUtils::getCurrentUsername).thenReturn(Optional.of("missing@burgerhub.com"));
            when(userRepository.findByEmail("missing@burgerhub.com")).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () -> menuItemService.getMenuItemsForCurrentRestaurant());
        }

        @Test
        @DisplayName("getCurrentUserRestaurantId - Throws IllegalStateException when user has no restaurant")
        void getCurrentUserRestaurantId_NoRestaurantAssigned_ThrowsException() {
            User unassignedUser = new User();
            unassignedUser.setEmail("unassigned@burgerhub.com");
            unassignedUser.setRestaurant(null);

            mockedSecurityUtils.when(SecurityUtils::getCurrentUsername).thenReturn(Optional.of("unassigned@burgerhub.com"));
            when(userRepository.findByEmail("unassigned@burgerhub.com")).thenReturn(Optional.of(unassignedUser));

            assertThrows(IllegalStateException.class, () -> menuItemService.getCurrentUserRestaurantId());
        }
    }

    // ==========================================
    // ADDITIONAL READ OPERATIONS & VALIDATION TESTS
    // ==========================================

    @Nested
    @DisplayName("Additional Read Operations and Guard Clause Edge Cases")
    class AdditionalReadOperationsTests {

        @Test
        @DisplayName("getAvailableMenuItemsForCurrentRestaurantByCategory - Success and Guard Clauses")
        void getAvailableMenuItemsForCurrentRestaurantByCategory_SuccessAndValidation() {
            mockAuthenticatedUser(mockStaffUser);
            when(menuItemRepository.findByRestaurantIdAndCategoryIdAndAvailableTrue(tenantId, 10L))
                    .thenReturn(List.of(mockMenuItem));

            List<MenuItem> items = menuItemService.getAvailableMenuItemsForCurrentRestaurantByCategory(10L);
            assertEquals(1, items.size());

            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getAvailableMenuItemsForCurrentRestaurantByCategory(null));
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getAvailableMenuItemsForCurrentRestaurantByCategory(0L));
        }

        @Test
        @DisplayName("getMenuItemsByRestaurantAndCategory - Success and Validations")
        void getMenuItemsByRestaurantAndCategory_SuccessAndValidations() {
            mockAuthenticatedUser(mockStaffUser);
            when(menuItemRepository.findByRestaurantIdAndCategoryId(tenantId, 10L))
                    .thenReturn(List.of(mockMenuItem));

            List<MenuItem> items = menuItemService.getMenuItemsByRestaurantAndCategory(tenantId, 10L);
            assertEquals(1, items.size());

            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getMenuItemsByRestaurantAndCategory(null, 10L));
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getMenuItemsByRestaurantAndCategory(0L, 10L));
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getMenuItemsByRestaurantAndCategory(tenantId, null));
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getMenuItemsByRestaurantAndCategory(tenantId, -1L));
        }

        @Test
        @DisplayName("getMenuItemsByRestaurant - Invalid Input Guards")
        void getMenuItemsByRestaurant_InvalidInputGuards() {
            assertThrows(InvalidInputException.class, () -> menuItemService.getMenuItemsByRestaurant(null));
            assertThrows(InvalidInputException.class, () -> menuItemService.getMenuItemsByRestaurant(0L));
        }

        @Test
        @DisplayName("getAvailableMenuItemsByRestaurant - Invalid Input Guards")
        void getAvailableMenuItemsByRestaurant_InvalidInputGuards() {
            assertThrows(InvalidInputException.class, () -> menuItemService.getAvailableMenuItemsByRestaurant(null));
            assertThrows(InvalidInputException.class, () -> menuItemService.getAvailableMenuItemsByRestaurant(0L));
        }

        @Test
        @DisplayName("getAvailableMenuItemsByRestaurantAndCategory - Success and Validations")
        void getAvailableMenuItemsByRestaurantAndCategory_SuccessAndValidations() {
            when(menuItemRepository.findByRestaurantIdAndCategoryIdAndAvailableTrue(tenantId, 10L))
                    .thenReturn(List.of(mockMenuItem));

            List<MenuItem> items = menuItemService.getAvailableMenuItemsByRestaurantAndCategory(tenantId, 10L);
            assertEquals(1, items.size());

            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getAvailableMenuItemsByRestaurantAndCategory(null, 10L));
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getAvailableMenuItemsByRestaurantAndCategory(0L, 10L));
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getAvailableMenuItemsByRestaurantAndCategory(tenantId, null));
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.getAvailableMenuItemsByRestaurantAndCategory(tenantId, 0L));
        }

        @Test
        @DisplayName("getMenuItemById - Layer 2 Null Restaurant Guard")
        void getMenuItemById_NullRestaurantOnItem_ThrowsException() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);
            MenuItem itemWithNullRestaurant = new MenuItem();
            itemWithNullRestaurant.setId(100L);
            itemWithNullRestaurant.setRestaurant(null);

            when(menuItemRepository.findByIdAndRestaurantId(100L, tenantId))
                    .thenReturn(Optional.of(itemWithNullRestaurant));

            assertThrows(ResourceNotFoundException.class, () -> menuItemService.getMenuItemById(100L));
        }

        @Test
        @DisplayName("getMenuItemById - Invalid Input Guards")
        void getMenuItemById_InvalidInputGuards() {
            assertThrows(InvalidInputException.class, () -> menuItemService.getMenuItemById(null));
            assertThrows(InvalidInputException.class, () -> menuItemService.getMenuItemById(0L));
        }
    }

    // ==========================================
    // C.R.U.D. EDGE CASES & LAYER 2 PROTECTIONS
    // ==========================================

    @Nested
    @DisplayName("C.R.U.D. Validation and Category Edge Cases")
    class CrudValidationAndEdgeCases {

        @Test
        @DisplayName("createMenuItemForCurrentRestaurant - Guard Clauses and Missing Entities")
        void createMenuItem_GuardClausesAndMissingEntities() {
            mockAuthenticatedUser(mockStaffUser);

            // Null or blank name checks
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.createMenuItemForCurrentRestaurant(null));
            MenuItem blankName = new MenuItem();
            blankName.setName("   ");
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.createMenuItemForCurrentRestaurant(blankName));

            // Null price check
            MenuItem nullPrice = new MenuItem();
            nullPrice.setName("Valid Name");
            nullPrice.setPrice(null);
            assertThrows(InvalidInputException.class,
                    () -> menuItemService.createMenuItemForCurrentRestaurant(nullPrice));

            // Restaurant entity missing in DB
            MenuItem validPayload = new MenuItem();
            validPayload.setName("Burger");
            validPayload.setPrice(BigDecimal.valueOf(10.00));
            when(restaurantRepository.findById(tenantId)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class,
                    () -> menuItemService.createMenuItemForCurrentRestaurant(validPayload));

            // Category entity missing in DB
            when(restaurantRepository.findById(tenantId)).thenReturn(Optional.of(mockRestaurant));
            validPayload.setCategory(mockCategory);
            when(categoryRepository.findById(10L)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class,
                    () -> menuItemService.createMenuItemForCurrentRestaurant(validPayload));
        }

        @Test
        @DisplayName("updateMenuItem - Guard Clauses and Category Updates")
        void updateMenuItem_GuardClausesAndCategoryUpdates() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);

            MenuItem validDetails = new MenuItem();
            validDetails.setName("New Name");
            validDetails.setPrice(BigDecimal.valueOf(10.00));

            // Invalid ID
            assertThrows(InvalidInputException.class, () -> menuItemService.updateMenuItem(null, validDetails));
            assertThrows(InvalidInputException.class, () -> menuItemService.updateMenuItem(0L, validDetails));

            // Invalid details payload / name / price
            assertThrows(InvalidInputException.class, () -> menuItemService.updateMenuItem(100L, null));
            MenuItem invalidName = new MenuItem();
            invalidName.setName(" ");
            assertThrows(InvalidInputException.class, () -> menuItemService.updateMenuItem(100L, invalidName));
            MenuItem invalidPrice = new MenuItem();
            invalidPrice.setName("Valid");
            invalidPrice.setPrice(BigDecimal.valueOf(-5.00));
            assertThrows(InvalidInputException.class, () -> menuItemService.updateMenuItem(100L, invalidPrice));

            // Layer 2 Assertion Check (Mismatched restaurant on retrieved entity)
            Restaurant wrongTenant = new Restaurant();
            wrongTenant.setId(99L);
            MenuItem mismatchedItem = new MenuItem();
            mismatchedItem.setId(100L);
            mismatchedItem.setRestaurant(wrongTenant);

            when(menuItemRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.of(mismatchedItem));
            assertThrows(ResourceNotFoundException.class, () -> menuItemService.updateMenuItem(100L, validDetails));

            // Category Update - Category Missing in DB
            when(menuItemRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.of(mockMenuItem));
            validDetails.setCategory(mockCategory);
            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class, () -> menuItemService.updateMenuItem(100L, validDetails));

            // Category Update - Category Tenant Mismatch
            Category wrongCategory = new Category();
            wrongCategory.setId(10L);
            wrongCategory.setRestaurant(wrongTenant);
            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId)).thenReturn(Optional.of(wrongCategory));
            assertThrows(ResourceNotFoundException.class, () -> menuItemService.updateMenuItem(100L, validDetails));

            // Category Update - Success
            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId)).thenReturn(Optional.of(mockCategory));
            when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));
            MenuItem result = menuItemService.updateMenuItem(100L, validDetails);
            assertEquals(mockCategory, result.getCategory());
        }

        @Test
        @DisplayName("deleteMenuItem - Layer 2 Mismatch Assertion and Guard Clauses")
        void deleteMenuItem_Layer2MismatchAndGuards() {
            assertThrows(InvalidInputException.class, () -> menuItemService.deleteMenuItem(null));
            assertThrows(InvalidInputException.class, () -> menuItemService.deleteMenuItem(0L));

            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);
            Restaurant wrongTenant = new Restaurant();
            wrongTenant.setId(99L);
            MenuItem mismatchedItem = new MenuItem();
            mismatchedItem.setId(100L);
            mismatchedItem.setRestaurant(wrongTenant);

            when(menuItemRepository.findByIdAndRestaurantId(100L, tenantId)).thenReturn(Optional.of(mismatchedItem));
            assertThrows(ResourceNotFoundException.class, () -> menuItemService.deleteMenuItem(100L));
        }
    }

    // ==========================================
    // EXPLICIT RESTAURANT CRUD OVERLOAD TESTS
    // ==========================================

    @Nested
    @DisplayName("Explicit Restaurant Overload Operations")
    class ExplicitRestaurantOverloadTests {

        @Test
        @DisplayName("createMenuItemForRestaurant - Success and Missing Entities")
        void createMenuItemForRestaurant_SuccessAndMissingEntities() {
            when(restaurantRepository.findById(tenantId)).thenReturn(Optional.of(mockRestaurant));
            when(categoryRepository.findById(10L)).thenReturn(Optional.of(mockCategory));
            when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));

            MenuItem created = menuItemService.createMenuItemForRestaurant(tenantId, 10L, mockMenuItem);
            assertNotNull(created);

            // Missing Restaurant
            when(restaurantRepository.findById(tenantId)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class,
                    () -> menuItemService.createMenuItemForRestaurant(tenantId, 10L, mockMenuItem));

            // Missing Category
            when(restaurantRepository.findById(tenantId)).thenReturn(Optional.of(mockRestaurant));
            when(categoryRepository.findById(10L)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class,
                    () -> menuItemService.createMenuItemForRestaurant(tenantId, 10L, mockMenuItem));
        }

        @Test
        @DisplayName("updateMenuItemForRestaurant - Success, Missing Item, and Tenant Mismatch")
        void updateMenuItemForRestaurant_Tests() {
            MenuItem details = new MenuItem();
            details.setName("Overload Name");
            details.setDescription("Overload Desc");
            details.setPrice(BigDecimal.valueOf(15.00));
            details.setAvailable(true);

            // Item Missing
            when(menuItemRepository.findById(100L)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class,
                    () -> menuItemService.updateMenuItemForRestaurant(100L, tenantId, details));

            // Tenant Mismatch
            Restaurant otherRestaurant = new Restaurant();
            otherRestaurant.setId(2L);
            MenuItem otherItem = new MenuItem();
            otherItem.setRestaurant(otherRestaurant);
            when(menuItemRepository.findById(100L)).thenReturn(Optional.of(otherItem));
            assertThrows(IllegalArgumentException.class,
                    () -> menuItemService.updateMenuItemForRestaurant(100L, tenantId, details));

            // Success
            when(menuItemRepository.findById(100L)).thenReturn(Optional.of(mockMenuItem));
            when(menuItemRepository.save(any(MenuItem.class))).thenAnswer(inv -> inv.getArgument(0));
            MenuItem updated = menuItemService.updateMenuItemForRestaurant(100L, tenantId, details);
            assertEquals("Overload Name", updated.getName());
        }

        @Test
        @DisplayName("deleteMenuItemForRestaurant - Success, Missing Item, and Tenant Mismatch")
        void deleteMenuItemForRestaurant_Tests() {
            // Item Missing
            when(menuItemRepository.findById(100L)).thenReturn(Optional.empty());
            assertThrows(ResourceNotFoundException.class,
                    () -> menuItemService.deleteMenuItemForRestaurant(100L, tenantId));

            // Tenant Mismatch
            Restaurant otherRestaurant = new Restaurant();
            otherRestaurant.setId(2L);
            MenuItem otherItem = new MenuItem();
            otherItem.setRestaurant(otherRestaurant);
            when(menuItemRepository.findById(100L)).thenReturn(Optional.of(otherItem));
            assertThrows(IllegalArgumentException.class,
                    () -> menuItemService.deleteMenuItemForRestaurant(100L, tenantId));

            // Success
            when(menuItemRepository.findById(100L)).thenReturn(Optional.of(mockMenuItem));
            menuItemService.deleteMenuItemForRestaurant(100L, tenantId);
            verify(menuItemRepository).delete(mockMenuItem);
        }
    }
}