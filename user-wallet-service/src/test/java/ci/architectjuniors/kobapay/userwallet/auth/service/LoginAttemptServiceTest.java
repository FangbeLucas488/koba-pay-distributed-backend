package ci.architectjuniors.kobapay.userwallet.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import ci.architectjuniors.kobapay.userwallet.service.auth.LoginAttemptService;
import org.junit.jupiter.api.Test;

/** Verifies the login-attempt threshold and reset behavior. */
class LoginAttemptServiceTest {

    private final LoginAttemptService service = new LoginAttemptService();

    @Test
    void notLockedInitially() {
        assertThat(service.isLocked("a")).isFalse();
    }

    @Test
    void notLockedBeforeMaxAttempts() {
        for (int i = 0; i < LoginAttemptService.MAX_ATTEMPTS - 1; i++)
            service.recordFailure("a");

        assertThat(service.isLocked("a")).isFalse();
    }

    @Test
    void lockedAfterMaxAttempts() {
        for (int i = 0; i < LoginAttemptService.MAX_ATTEMPTS; i++)
            service.recordFailure("a");

        assertThat(service.isLocked("a")).isTrue();
    }

    @Test
    void resetUnlocks() {
        for (int i = 0; i < LoginAttemptService.MAX_ATTEMPTS; i++)
            service.recordFailure("a");

        service.reset("a");

        assertThat(service.isLocked("a")).isFalse();
    }

    @Test
    void keysAreIndependent() {
        for (int i = 0; i < LoginAttemptService.MAX_ATTEMPTS; i++)
            service.recordFailure("a");

        assertThat(service.isLocked("b")).isFalse();
    }
}