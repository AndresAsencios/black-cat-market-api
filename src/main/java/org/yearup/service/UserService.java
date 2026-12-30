package org.yearup.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.models.Profile;
import org.yearup.models.User;
import org.yearup.models.authentication.RegisterUserDto;
import org.yearup.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

@Service
public class UserService
{
    private final UserRepository userRepository;
    private final ProfileService profileService;
    private final PasswordEncoder passwordEncoder;
    private final boolean courseAdminRegistration;

    public UserService(UserRepository userRepository, ProfileService profileService, PasswordEncoder passwordEncoder,
                       @Value("${app.registration.allow-course-admin:false}") boolean courseAdminRegistration,
                       @Value("${server.address:}") String serverAddress)
    {
        this.userRepository = userRepository;
        this.profileService = profileService;
        this.passwordEncoder = passwordEncoder;
        if (courseAdminRegistration && !serverAddress.equals("127.0.0.1") && !serverAddress.equals("::1"))
        {
            throw new IllegalStateException("Course administrator registration requires a loopback server address");
        }
        this.courseAdminRegistration = courseAdminRegistration;
    }

    public List<User> getAll()
    {
        return userRepository.findAll();
    }

    public User getUserById(int userId)
    {
        return userRepository.findById(userId).orElse(null);
    }

    public User getByUserName(String username)
    {
        return userRepository.findByUsername(username);
    }

    public int getIdByUsername(String username)
    {
        User user = userRepository.findByUsername(username);
        return user != null ? user.getId() : -1;
    }

    public boolean exists(String username)
    {
        return userRepository.existsByUsername(username);
    }

    @Transactional
    public User register(RegisterUserDto request)
    {
        String username = request.getUsername().strip();
        String password = request.getPassword();
        if (!password.equals(request.getConfirmPassword()) || password.getBytes(StandardCharsets.UTF_8).length > 72)
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password confirmation must match and fit BCrypt's 72-byte limit");
        }
        String role = switch (request.getRole().strip().toUpperCase(Locale.ROOT))
        {
            case "USER", "ROLE_USER" -> "ROLE_USER";
            case "ADMIN", "ROLE_ADMIN" -> {
                if (!courseAdminRegistration)
                {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator registration is disabled");
                }
                yield "ROLE_ADMIN";
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid registration role");
        };
        if (exists(username))
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User Already Exists.");
        }

        User user = userRepository.save(new User(0, username, passwordEncoder.encode(password), role));
        Profile profile = new Profile();
        profile.setUserId(user.getId());
        profileService.create(profile);
        return user;
    }
}
