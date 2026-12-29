package org.yearup.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.Profile;
import org.yearup.repository.ProfileRepository;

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
        existing.setFirstName(profile.getFirstName());
        existing.setLastName(profile.getLastName());
        existing.setPhone(profile.getPhone());
        existing.setEmail(profile.getEmail());
        existing.setAddress(profile.getAddress());
        existing.setCity(profile.getCity());
        existing.setState(profile.getState());
        existing.setZip(profile.getZip());

        // Save and return the updated profile
        return profileRepository.save(existing);
    }
}
