package org.yearup.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.Profile;
import org.yearup.repository.ProfileRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ProfileServiceTest
{
    @Mock
    private ProfileRepository profileRepository;

    @InjectMocks
    private ProfileService profileService;

    // ==================== CREATE TESTS ====================

    // A profile can be created when a user registers
    @Test
    void create_shouldSaveProfile()
    {
        // Arrange
        Profile profile = new Profile();
        profile.setUserId(4);

        when(profileRepository.save(profile))
                .thenReturn(profile);

        // Act
        Profile result = profileService.create(profile);

        // Assert
        assertNotNull(result);
        assertEquals(4, result.getUserId());

        verify(profileRepository).save(profile);
    }

    // ==================== GET TESTS ====================

    // Retrieve an existing profile by user ID
    @Test
    void getByUserId_shouldReturnCorrectProfile()
    {
        // Arrange
        Profile profile = new Profile();
        profile.setUserId(4);
        profile.setFirstName("Test");
        profile.setLastName("User");

        when(profileRepository.findById(4))
                .thenReturn(Optional.of(profile));

        // Act
        Profile result = profileService.getByUserId(4);

        // Assert
        assertNotNull(result);
        assertEquals(4, result.getUserId());
        assertEquals("Test", result.getFirstName());
        assertEquals("User", result.getLastName());

        verify(profileRepository).findById(4);
    }

    // Retrieving a nonexistent profile throws a 404 exception
    @Test
    void getByUserId_whenNotFound_shouldThrowException()
    {
        // Arrange
        when(profileRepository.findById(999))
                .thenReturn(Optional.empty());

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> profileService.getByUserId(999));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verify(profileRepository).findById(999);
    }

    // ==================== UPDATE TESTS ====================

    // All editable profile fields can be updated
    @Test
    void update_shouldUpdateProfileInformation()
    {
        // Arrange
        Profile existing = new Profile();
        existing.setUserId(4);

        Profile updated = new Profile();
        updated.setFirstName("Test");
        updated.setLastName("User");
        updated.setPhone("555-123-4567");
        updated.setEmail("testuser@example.com");
        updated.setAddress("123 Test Street");
        updated.setCity("Test City");
        updated.setState("TX");
        updated.setZip("12345");

        when(profileRepository.findById(4))
                .thenReturn(Optional.of(existing));

        when(profileRepository.save(existing))
                .thenReturn(existing);

        // Act
        Profile result = profileService.update(4, updated);

        // Assert
        assertEquals(4, result.getUserId());
        assertEquals("Test", result.getFirstName());
        assertEquals("User", result.getLastName());
        assertEquals("555-123-4567", result.getPhone());
        assertEquals("testuser@example.com", result.getEmail());
        assertEquals("123 Test Street", result.getAddress());
        assertEquals("Test City", result.getCity());
        assertEquals("TX", result.getState());
        assertEquals("12345", result.getZip());

        verify(profileRepository).findById(4);
        verify(profileRepository).save(existing);
    }

    // Updating a profile must not overwrite its original user ID
    @Test
    void update_shouldPreserveOriginalUserId()
    {
        // Arrange
        Profile existing = new Profile();
        existing.setUserId(4);

        Profile updated = new Profile();
        updated.setUserId(2);
        updated.setFirstName("Test");

        when(profileRepository.findById(4))
                .thenReturn(Optional.of(existing));

        when(profileRepository.save(existing))
                .thenReturn(existing);

        // Act
        Profile result = profileService.update(4, updated);

        // Assert
        assertEquals(4, result.getUserId());
        assertEquals("Test", result.getFirstName());

        verify(profileRepository).findById(4);
        verify(profileRepository, never()).findById(2);
        verify(profileRepository).save(existing);
    }

    // Updating a nonexistent profile throws a 404 exception
    @Test
    void update_whenNotFound_shouldThrowException()
    {
        // Arrange
        Profile updated = new Profile();
        updated.setFirstName("Test");

        when(profileRepository.findById(999))
                .thenReturn(Optional.empty());

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> profileService.update(999, updated));

        // Assert
        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verify(profileRepository).findById(999);
        verify(profileRepository, never()).save(any(Profile.class));
    }
}