package org.yearup.service;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.yearup.models.Profile;
import org.yearup.models.User;
import org.yearup.models.authentication.RegisterUserDto;
import org.yearup.repository.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

class CourseRegistrationTest
{
    @Test
    void explicitCourseModePermitsAnAdminOnLoopback()
    {
        UserRepository users = mock(UserRepository.class);
        ProfileService profiles = mock(ProfileService.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode("course-example")).thenReturn("fixture-hash");
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(42);
            return user;
        });
        UserService service = new UserService(users, profiles, encoder, true, "127.0.0.1");
        RegisterUserDto request = new RegisterUserDto();
        request.setUsername("course-admin");
        request.setPassword("course-example");
        request.setConfirmPassword("course-example");
        request.setRole("ADMIN");

        User registered = service.register(request);

        assertThat(registered.getRole()).isEqualTo("ROLE_ADMIN");
        assertThat(registered.getPassword()).isEqualTo("fixture-hash");
        verify(profiles).create(argThat((Profile profile) -> profile.getUserId() == 42));
    }

    @Test
    void explicitCourseModeRefusesANonLoopbackBind()
    {
        assertThatThrownBy(() -> new UserService(mock(UserRepository.class), mock(ProfileService.class),
                mock(PasswordEncoder.class), true, "0.0.0.0")).isInstanceOf(IllegalStateException.class);
    }
}
