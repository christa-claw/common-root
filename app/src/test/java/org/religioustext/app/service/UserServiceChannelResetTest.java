// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Christa Claw
package org.religioustext.app.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.religioustext.app.model.user.User;
import org.religioustext.app.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Password reset never reaches a channel (system) account: no link is sent, and a token issued
 * before the change is refused and cleared. A person claims a channel with their own account.
 *
 * @author Christa Claw
 * @version 1.3.14-SNAPSHOT
 * @since 1.3.14
 */
class UserServiceChannelResetTest {

    private final UserRepository repo = mock(UserRepository.class);
    private final MailService mail = mock(MailService.class);
    private final UserService service = new UserService(repo, mock(PasswordEncoder.class), mail);

    private static User channel() {
        final User u = new User();
        u.setEmail("contact@channel.example.org");
        u.setSystem(true);
        return u;
    }

    @Test
    void noResetLinkForAChannel() {
        when(repo.findByEmailIgnoreCase("contact@channel.example.org")).thenReturn(Optional.of(channel()));
        service.requestPasswordReset("contact@channel.example.org");
        verify(mail, never()).sendPasswordResetEmail(anyString(), anyString(), anyLong());
        verify(repo, never()).save(any());
    }

    @Test
    void anOldTokenForAChannelIsRefusedAndCleared() {
        final User u = channel();
        u.setPasswordResetToken("tok");
        u.setPasswordResetExpires(LocalDateTime.now().plusHours(1));
        when(repo.findByPasswordResetToken("tok")).thenReturn(Optional.of(u));
        assertThat(service.resetPassword("tok", "a-long-password")).isFalse();
        assertThat(u.getPasswordResetToken()).isNull();
        assertThat(u.isVerified()).isFalse();
    }

    @Test
    void aPersonStillGetsTheirLink() {
        final User u = new User();
        u.setEmail("jane@example.org");
        when(repo.findByEmailIgnoreCase("jane@example.org")).thenReturn(Optional.of(u));
        service.requestPasswordReset("jane@example.org");
        verify(mail).sendPasswordResetEmail(anyString(), anyString(), anyLong());
    }
}
