package org.yearup.controllers;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.yearup.models.Profile;
import org.yearup.models.User;
import org.yearup.service.ProfileService;
import org.yearup.service.UserService;

import java.security.Principal;

@RestController
@RequestMapping("/profile")
@CrossOrigin
@PreAuthorize("isAuthenticated()")
public class ProfileController
{
    private final ProfileService profileService;
    private final UserService userService;

    // Constructor injection
    public ProfileController(ProfileService profileService,
                             UserService userService)
    {
        this.profileService = profileService;
        this.userService = userService;
    }

    // GET - Retrieve the authenticated user's profile
    @GetMapping
    public Profile getProfile(Principal principal)
    {
        String userName = principal.getName();

        User user = userService.getByUserName(userName);

        return profileService.getByUserId(user.getId());
    }

    // PUT - Update the authenticated user's profile
    @PutMapping
    public Profile updateProfile(Principal principal,
                                 @RequestBody Profile profile)
    {
        String userName = principal.getName();

        User user = userService.getByUserName(userName);

        return profileService.update(user.getId(), profile);
    }
}
