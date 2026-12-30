package org.yearup.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.Profile;
import org.yearup.repository.ProfileRepository;

import java.util.Objects;

@Service
public class ProfileService
{
    private final ProfileRepository profileRepository;

    // Constructor injection
    public ProfileService(ProfileRepository profileRepository)
    {
        this.profileRepository = profileRepository;
    }

    // Create a profile when a new user registers
    public Profile create(Profile profile)
    {
        return profileRepository.save(profile);
    }

    // Retrieve a profile using the user's ID
    public Profile getByUserId(int userId)
    {
        return profileRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Profile not found"));
    }

    // Update the authenticated user's existing profile
    public Profile update(int userId, Profile profile)
    {
        Profile existing = getByUserId(userId);

        // Update editable profile information
        existing.setFirstName(Objects.requireNonNullElse(profile.getFirstName(), existing.getFirstName()));
        existing.setLastName(Objects.requireNonNullElse(profile.getLastName(), existing.getLastName()));
        existing.setPhone(Objects.requireNonNullElse(profile.getPhone(), existing.getPhone()));
        existing.setEmail(Objects.requireNonNullElse(profile.getEmail(), existing.getEmail()));
        existing.setAddress(Objects.requireNonNullElse(profile.getAddress(), existing.getAddress()));
        existing.setCity(Objects.requireNonNullElse(profile.getCity(), existing.getCity()));
        existing.setState(Objects.requireNonNullElse(profile.getState(), existing.getState()));
        existing.setZip(Objects.requireNonNullElse(profile.getZip(), existing.getZip()));

        // Save and return the updated profile
        return profileRepository.save(existing);
    }
}
