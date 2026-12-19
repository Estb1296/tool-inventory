package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.Category;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.CategoryRepository;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.repository.UserRepository;
import com.restaurant.saas_backend.security.SecurityUtils;
import com.restaurant.saas_backend.service.CategoryService;
import com.restaurant.saas_backend.service.RestaurantService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;


import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RestaurantRepository restaurantRepository;

    @Mock
    private RestaurantService restaurantService;

    @InjectMocks
    private CategoryService categoryService;

    private MockedStatic<SecurityUtils> securityUtilsMockedStatic;

    private final Long tenantId = 1L;
    private final String userEmail = "admin@restaurant.com";
    private User mockUser;
    private Restaurant mockRestaurant;

    @BeforeEach
    void setUp() {
        securityUtilsMockedStatic = mockStatic(SecurityUtils.class);

        mockRestaurant = new Restaurant();
        mockRestaurant.setId(tenantId);

        mockUser = new User();
        mockUser.setEmail(userEmail);
        mockUser.setRestaurant(mockRestaurant);
    }

    @AfterEach
    void tearDown() {
        securityUtilsMockedStatic.close();
    }

    private void mockAuthenticatedUser() {
        securityUtilsMockedStatic.when(SecurityUtils::getCurrentUsername)
                .thenReturn(Optional.of(userEmail));
        when(userRepository.findByEmail(userEmail))
                .thenReturn(Optional.of(mockUser));
    }

    // ==========================================
    // READ & TENANT ACCESS TESTS
    // ==========================================
    @Nested
    class ReadOperationsTests {

        @Test
        void getCategoryForCurrentRestaurant_Success() {
            mockAuthenticatedUser();
            Category category = new Category();
            category.setId(10L);
            category.setRestaurant(mockRestaurant);

            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId))
                    .thenReturn(Optional.of(category));

            Category result = categoryService.getCategoryForCurrentRestaurant(10L);

            assertNotNull(result);
            assertEquals(10L, result.getId());
        }

        @Test
        void getCategoryForCurrentRestaurant_InvalidId_ThrowsException() {
            assertThrows(InvalidInputException.class, () ->
                    categoryService.getCategoryForCurrentRestaurant(0L));
        }

        @Test
        void getCategoryByIdAndRestaurant_CrossTenant_ThrowsAccessDenied() {
            mockAuthenticatedUser(); // Authenticated as tenant 1

            Long otherTenantId = 2L;

            // Attempting to request tenant 2's category explicitly triggers validateTenantAccess
            assertThrows(AccessDeniedException.class, () ->
                    categoryService.getCategoryByIdAndRestaurant(10L, otherTenantId));
        }
    }

    // ==========================================
    // C.R.U.D. OPERATIONS TESTS
    // ==========================================
    @Nested
    class CrudOperationsTests {

        @Test
        void createCategoryForCurrentRestaurant_Success() {
            mockAuthenticatedUser();

            Category newCategory = new Category();
            newCategory.setName("Desserts");

            when(categoryRepository.existsByNameAndRestaurantId("Desserts", tenantId))
                    .thenReturn(false);
            when(restaurantRepository.findById(tenantId))
                    .thenReturn(Optional.of(mockRestaurant));
            when(categoryRepository.save(any(Category.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            Category created = categoryService.createCategoryForCurrentRestaurant(newCategory);

            assertNotNull(created);
            assertEquals("Desserts", created.getName());
            assertEquals(mockRestaurant, created.getRestaurant());
        }

        @Test
        void updateCategory_Success() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);

            Category existingCategory = new Category();
            existingCategory.setId(10L);
            existingCategory.setName("Old Name");

            Category updatedDetails = new Category();
            updatedDetails.setName("New Name");
            updatedDetails.setDescription("Updated Description");

            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId))
                    .thenReturn(Optional.of(existingCategory));
            when(categoryRepository.save(any(Category.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            Category result = categoryService.updateCategory(10L, updatedDetails);

            assertEquals("New Name", result.getName());
            assertEquals("Updated Description", result.getDescription());
        }

        @Test
        void deleteCategory_Success() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);

            Category category = new Category();
            category.setId(10L);

            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId))
                    .thenReturn(Optional.of(category));

            categoryService.deleteCategory(10L);

            verify(categoryRepository, times(1)).delete(category);
        }

        @Test
        void deleteCategory_CrossTenant_ThrowsResourceNotFoundException() {
            // Given: Current logged-in tenant is 1L
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);

            // Category ID 10 exists, but belongs to tenant 2L.
            // Querying findByIdAndRestaurantId(10L, 1L) returns Optional.empty()
            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId))
                    .thenReturn(Optional.empty());

            // Act & Assert: Service design intentionally throws ResourceNotFoundException (404)
            // to hide resource existence across tenant boundaries.
            assertThrows(ResourceNotFoundException.class, () ->
                    categoryService.deleteCategory(10L));

            verify(categoryRepository, never()).delete(any(Category.class));
        }

        @Test
        void deleteCategory_NonExistentId_ThrowsResourceNotFoundException() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);

            when(categoryRepository.findByIdAndRestaurantId(999L, tenantId))
                    .thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                    categoryService.deleteCategory(999L));

            verify(categoryRepository, never()).delete(any(Category.class));
        }
    }
    // ==========================================
    // AUTHENTICATION & HELPER EDGE CASES
    // ==========================================
    @Nested
    class AuthenticationAndHelperEdgeCases {

        @Test
        void getCurrentAuthenticatedUser_NoUsernameInContext_ThrowsIllegalStateException() {
            securityUtilsMockedStatic.when(SecurityUtils::getCurrentUsername)
                    .thenReturn(Optional.empty());

            assertThrows(IllegalStateException.class, () ->
                    categoryService.getCategoriesForCurrentRestaurant());
        }

        @Test
        void getCurrentAuthenticatedUser_UserNotFoundInDb_ThrowsResourceNotFoundException() {
            securityUtilsMockedStatic.when(SecurityUtils::getCurrentUsername)
                    .thenReturn(Optional.of(userEmail));
            when(userRepository.findByEmail(userEmail))
                    .thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                    categoryService.getCategoriesForCurrentRestaurant());
        }

        @Test
        void getCurrentUserRestaurantId_UnassignedUser_ThrowsIllegalStateException() {
            securityUtilsMockedStatic.when(SecurityUtils::getCurrentUsername)
                    .thenReturn(Optional.of(userEmail));

            User unassignedUser = new User();
            unassignedUser.setEmail(userEmail);
            unassignedUser.setRestaurant(null);

            when(userRepository.findByEmail(userEmail))
                    .thenReturn(Optional.of(unassignedUser));

            assertThrows(IllegalStateException.class, () ->
                    categoryService.getCurrentUserRestaurantId());
        }
    }

    // ==========================================
    // READ OPERATIONS & VALIDATION EDGE CASES
    // ==========================================
    @Nested
    class AdditionalReadOperationsTests {

        @Test
        void getCategoriesForCurrentRestaurant_Success() {
            mockAuthenticatedUser();
            categoryService.getCategoriesForCurrentRestaurant();
            verify(categoryRepository).findByRestaurantIdOrderByDisplayOrderAsc(tenantId);
        }

        @Test
        void getCategoryForCurrentRestaurant_NotFound_ThrowsResourceNotFoundException() {
            mockAuthenticatedUser();
            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId))
                    .thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                    categoryService.getCategoryForCurrentRestaurant(10L));
        }

        @Test
        void getCategoryForCurrentRestaurant_NullId_ThrowsInvalidInputException() {
            assertThrows(InvalidInputException.class, () ->
                    categoryService.getCategoryForCurrentRestaurant(null));
        }

        @Test
        void getCategoriesByRestaurant_Success() {
            mockAuthenticatedUser();
            categoryService.getCategoriesByRestaurant(tenantId);
            verify(categoryRepository).findByRestaurantId(tenantId);
        }

        @Test
        void getCategoriesByRestaurant_InvalidId_ThrowsInvalidInputException() {
            assertThrows(InvalidInputException.class, () ->
                    categoryService.getCategoriesByRestaurant(null));
            assertThrows(InvalidInputException.class, () ->
                    categoryService.getCategoriesByRestaurant(0L));
        }

        @Test
        void getCategoriesByRestaurantOrdered_Success() {
            categoryService.getCategoriesByRestaurantOrdered(tenantId);
            verify(categoryRepository).findByRestaurantIdOrderByDisplayOrderAsc(tenantId);
        }

        @Test
        void getCategoriesByRestaurantOrdered_InvalidId_ThrowsInvalidInputException() {
            assertThrows(InvalidInputException.class, () ->
                    categoryService.getCategoriesByRestaurantOrdered(null));
            assertThrows(InvalidInputException.class, () ->
                    categoryService.getCategoriesByRestaurantOrdered(-1L));
        }

        @Test
        void getCategoryByIdAndRestaurant_Success() {
            mockAuthenticatedUser();
            Category category = new Category();
            category.setId(10L);

            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId))
                    .thenReturn(Optional.of(category));

            Category result = categoryService.getCategoryByIdAndRestaurant(10L, tenantId);
            assertNotNull(result);
            assertEquals(10L, result.getId());
        }

        @Test
        void getCategoryByIdAndRestaurant_NotFound_ThrowsResourceNotFoundException() {
            mockAuthenticatedUser();
            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId))
                    .thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                    categoryService.getCategoryByIdAndRestaurant(10L, tenantId));
        }

        @Test
        void getCategoryByIdAndRestaurant_InvalidInputs_ThrowsInvalidInputException() {
            assertThrows(InvalidInputException.class, () ->
                    categoryService.getCategoryByIdAndRestaurant(null, tenantId));
            assertThrows(InvalidInputException.class, () ->
                    categoryService.getCategoryByIdAndRestaurant(0L, tenantId));
            assertThrows(InvalidInputException.class, () ->
                    categoryService.getCategoryByIdAndRestaurant(10L, null));
            assertThrows(InvalidInputException.class, () ->
                    categoryService.getCategoryByIdAndRestaurant(10L, -1L));
        }

        @Test
        void checkCategoryExistsInRestaurant_Success() {
            when(categoryRepository.existsByNameAndRestaurantId("Appetizers", tenantId))
                    .thenReturn(true);

            boolean exists = categoryService.checkCategoryExistsInRestaurant(" Appetizers ", tenantId);
            assertTrue(exists);
        }

        @Test
        void checkCategoryExistsInRestaurant_InvalidInputs_ThrowsInvalidInputException() {
            assertThrows(InvalidInputException.class, () ->
                    categoryService.checkCategoryExistsInRestaurant(null, tenantId));
            assertThrows(InvalidInputException.class, () ->
                    categoryService.checkCategoryExistsInRestaurant("   ", tenantId));
            assertThrows(InvalidInputException.class, () ->
                    categoryService.checkCategoryExistsInRestaurant("Drinks", null));
            assertThrows(InvalidInputException.class, () ->
                    categoryService.checkCategoryExistsInRestaurant("Drinks", 0L));
        }
    }

    // ==========================================
    // C.R.U.D. EDGE CASES & VALIDATIONS
    // ==========================================
    @Nested
    class AdditionalCrudOperationsTests {

        @Test
        void createCategoryForCurrentRestaurant_NullOrEmptyName_ThrowsInvalidInputException() {
            assertThrows(InvalidInputException.class, () ->
                    categoryService.createCategoryForCurrentRestaurant(null));

            Category emptyCat = new Category();
            emptyCat.setName("   ");
            assertThrows(InvalidInputException.class, () ->
                    categoryService.createCategoryForCurrentRestaurant(emptyCat));
        }

        @Test
        void createCategoryForCurrentRestaurant_DuplicateName_ThrowsInvalidInputException() {
            mockAuthenticatedUser();
            Category newCategory = new Category();
            newCategory.setName("Desserts");

            when(categoryRepository.existsByNameAndRestaurantId("Desserts", tenantId))
                    .thenReturn(true);

            assertThrows(InvalidInputException.class, () ->
                    categoryService.createCategoryForCurrentRestaurant(newCategory));
        }

        @Test
        void createCategoryForCurrentRestaurant_RestaurantNotFound_ThrowsResourceNotFoundException() {
            mockAuthenticatedUser();
            Category newCategory = new Category();
            newCategory.setName("Desserts");

            when(categoryRepository.existsByNameAndRestaurantId("Desserts", tenantId))
                    .thenReturn(false);
            when(restaurantRepository.findById(tenantId))
                    .thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                    categoryService.createCategoryForCurrentRestaurant(newCategory));
        }

        @Test
        void updateCategory_InvalidInputs_ThrowsInvalidInputException() {
            Category validCategory = new Category();
            validCategory.setName("Valid");

            assertThrows(InvalidInputException.class, () ->
                    categoryService.updateCategory(null, validCategory));
            assertThrows(InvalidInputException.class, () ->
                    categoryService.updateCategory(0L, validCategory));
            assertThrows(InvalidInputException.class, () ->
                    categoryService.updateCategory(10L, null));

            Category emptyNameCategory = new Category();
            emptyNameCategory.setName("  ");
            assertThrows(InvalidInputException.class, () ->
                    categoryService.updateCategory(10L, emptyNameCategory));
        }

        @Test
        void updateCategory_NotFound_ThrowsResourceNotFoundException() {
            when(restaurantService.getCurrentUserRestaurantId()).thenReturn(tenantId);
            when(categoryRepository.findByIdAndRestaurantId(10L, tenantId))
                    .thenReturn(Optional.empty());

            Category updatedDetails = new Category();
            updatedDetails.setName("New Name");

            assertThrows(ResourceNotFoundException.class, () ->
                    categoryService.updateCategory(10L, updatedDetails));
        }
    }
}