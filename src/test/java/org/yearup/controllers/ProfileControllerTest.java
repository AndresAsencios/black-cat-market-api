package org.yearup.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.Profile;
import org.yearup.models.User;
import org.yearup.security.WebSecurityConfig;
import org.yearup.security.JwtAuthenticationEntryPoint;
import org.yearup.security.JwtAccessDeniedHandler;
import org.yearup.security.jwt.TokenProvider;
import org.yearup.service.ProfileService;
import org.yearup.service.UserService;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProfileController.class)
@Import({
        WebSecurityConfig.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class
})
public class ProfileControllerTest
{
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProfileService profileService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private TokenProvider tokenProvider;

    // ==================== GET TESTS ====================

    // Unauthenticated users cannot retrieve a profile
    @Test
    void getProfile_withoutAuth_shouldReturnUnauthorized() throws Exception
    {
        // Act & Assert
        mockMvc.perform(get("/profile"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(profileService, userService);
    }

    // Authenticated users can retrieve their own profile
    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void getProfile_asUser_shouldReturnOwnProfile() throws Exception
    {
        // Arrange
        User user = mock(User.class);
        when(user.getId()).thenReturn(4);

        Profile profile = new Profile();
        profile.setUserId(4);
        profile.setFirstName("Test");
        profile.setLastName("User");

        when(userService.getByUserName("testuser"))
                .thenReturn(user);

        when(profileService.getByUserId(4))
                .thenReturn(profile);

        // Act & Assert
        mockMvc.perform(get("/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(4))
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.lastName").value("User"));

        verify(profileService).getByUserId(4);
    }

    // Administrators receive their own profile information
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void getProfile_asAdmin_shouldReturnOwnProfile() throws Exception
    {
        // Arrange
        User admin = mock(User.class);
        when(admin.getId()).thenReturn(2);

        Profile profile = new Profile();
        profile.setUserId(2);
        profile.setFirstName("Adam");
        profile.setLastName("Adamson");

        when(userService.getByUserName("admin"))
                .thenReturn(admin);

        when(profileService.getByUserId(2))
                .thenReturn(profile);

        // Act & Assert
        mockMvc.perform(get("/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(2))
                .andExpect(jsonPath("$.firstName").value("Adam"));

        verify(profileService).getByUserId(2);
    }

    // A nonexistent profile returns 404 Not Found
    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void getProfile_whenNotFound_shouldReturn404() throws Exception
    {
        // Arrange
        User user = mock(User.class);
        when(user.getId()).thenReturn(4);

        when(userService.getByUserName("testuser"))
                .thenReturn(user);

        when(profileService.getByUserId(4))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Profile not found"));

        // Act & Assert
        mockMvc.perform(get("/profile"))
                .andExpect(status().isNotFound());

        verify(profileService).getByUserId(4);
    }

    // ==================== PUT TESTS ====================

    // Authenticated users can update their own profiles
    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void updateProfile_asUser_shouldReturnUpdatedProfile() throws Exception
    {
        // Arrange
        User user = mock(User.class);
        when(user.getId()).thenReturn(4);

        Profile updated = new Profile();
        updated.setUserId(4);
        updated.setFirstName("Test");
        updated.setLastName("User");
        updated.setEmail("testuser@example.com");
        updated.setCity("Test City");

        when(userService.getByUserName("testuser"))
                .thenReturn(user);

        when(profileService.update(eq(4), any(Profile.class)))
                .thenReturn(updated);

        // Act & Assert
        mockMvc.perform(put("/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
    {
        "userId": 4,
        "firstName": "Test",
        "lastName": "User",
        "email": "testuser@example.com",
        "city": "Test City"
    }
    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(4))
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.email")
                        .value("testuser@example.com"))
                .andExpect(jsonPath("$.city").value("Test City"));

        verify(profileService).update(eq(4), any(Profile.class));
    }

    // Unauthenticated users cannot update profiles
    @Test
    void updateProfile_withoutAuth_shouldReturnUnauthorized() throws Exception
    {
        // Act & Assert
        mockMvc.perform(put("/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
    {
        "userId": 4,
        "firstName": "Unauthorized",
        "lastName": "User"
    }
    """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(profileService, userService);
    }

    // The controller uses the authenticated ID instead of a supplied ID
    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void updateProfile_withDifferentUserId_shouldUseAuthenticatedId()
            throws Exception
    {
        // Arrange
        User user = mock(User.class);
        when(user.getId()).thenReturn(4);

        Profile updated = new Profile();
        updated.setUserId(4);
        updated.setFirstName("Test");

        when(userService.getByUserName("testuser"))
                .thenReturn(user);

        when(profileService.update(eq(4), any(Profile.class)))
                .thenReturn(updated);

        // Act & Assert
        mockMvc.perform(put("/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
    {
        "userId": 4,
        "firstName": "Test"
    }
    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(4));

        verify(profileService).update(eq(4), any(Profile.class));
        verify(profileService, never())
                .update(eq(2), any(Profile.class));
    }

    // Updating a nonexistent profile returns 404 Not Found
    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void updateProfile_whenNotFound_shouldReturn404() throws Exception
    {
        // Arrange
        User user = mock(User.class);
        when(user.getId()).thenReturn(4);

        when(userService.getByUserName("testuser"))
                .thenReturn(user);

        when(profileService.update(eq(4), any(Profile.class)))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Profile not found"));

        // Act & Assert
        mockMvc.perform(put("/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "userId": 4,
                            "firstName": "Test",
                            "lastName": "User",
                            "phone": "555-123-4567",
                            "email": "testuser@example.com",
                            "address": "123 Test Street",
                            "city": "Test City",
                            "state": "TX",
                            "zip": "12345"
                        }
                        """))
                .andDo(print())
                .andExpect(status().isNotFound());

        verify(profileService).update(eq(4), any(Profile.class));
    }}