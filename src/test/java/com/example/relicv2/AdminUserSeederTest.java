package com.example.relicv2;

import com.example.relicv2.enums.Role;
import com.example.relicv2.model.User;
import com.example.relicv2.repository.UserRepository;
import com.example.relicv2.util.AdminUserSeeder;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserSeederTest {

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void createsTheFirstAdminFromTheSettings() {
        new AdminUserSeeder(users, encoder, "owner@relic.test", "from-the-settings").seed();

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("owner@relic.test");
        assertThat(saved.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(encoder.matches("from-the-settings", saved.getValue().getPassword())).isTrue();
    }

    @Test
    void createsNoAdminWhenTheSettingsAreMissing() {
        new AdminUserSeeder(users, encoder, "", "").seed();
        new AdminUserSeeder(users, encoder, "owner@relic.test", "").seed();

        verify(users, never()).save(any());
    }

    @Test
    void leavesAnExistingAdminAlone() {
        when(users.findByRole(Role.ADMIN)).thenReturn(List.of(new User()));

        new AdminUserSeeder(users, encoder, "owner@relic.test", "from-the-settings").seed();

        verify(users, never()).save(any());
    }
}
