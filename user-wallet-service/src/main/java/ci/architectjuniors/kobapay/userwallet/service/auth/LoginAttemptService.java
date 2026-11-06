package ci.architectjuniors.kobapay.userwallet.service.auth;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

/** Tracks failed login attempts and temporary account locks. */
@Component
public class LoginAttemptService {

    public static final int MAX_ATTEMPTS = 5;

    // expireAfterWrite: the window starts at the first failure. maximumSize: no
    // memory saturation.
    private final Cache<String, AtomicInteger> failures = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(15)).maximumSize(10_000).build();

    /** Returns whether the identifier has reached the failure limit. */
    public boolean isLocked(String key) {
        AtomicInteger count = failures.getIfPresent(key);
        return count != null && count.get() >= MAX_ATTEMPTS;
    }

    /** Records one failed login attempt for the identifier. */
    public void recordFailure(String key) {
        failures.get(key, k -> new AtomicInteger()).incrementAndGet();
    }

    /** Clears the failed-attempt count after a successful login. */
    public void reset(String key) {
        failures.invalidate(key);
    }
}