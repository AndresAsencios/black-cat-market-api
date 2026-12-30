package org.yearup.controllers;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.yearup.models.Profile;
import org.yearup.models.User;
import org.yearup.security.SecurityUtils;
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

        return profileService.getByUserId(SecurityUtils.requireUserId(user));
    }

    // PUT - Update the authenticated user's profile
    @PutMapping
    public Profile updateProfile(Principal principal,
                                 @Valid @RequestBody Profile profile)
    {
        String userName = principal.getName();

        User user = userService.getByUserName(userName);

        return profileService.update(SecurityUtils.requireUserId(user), profile);
    }
}
