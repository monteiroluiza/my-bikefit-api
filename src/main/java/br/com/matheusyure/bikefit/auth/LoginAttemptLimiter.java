package br.com.matheusyure.bikefit.auth;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/** Limite simples em memoria: 5 falhas por e-mail a cada 15 minutos. */
@Component
public class LoginAttemptLimiter {

    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private record Entry(int failures, Instant windowStart) { }

    private final ConcurrentHashMap<String, Entry> attempts = new ConcurrentHashMap<>();

    public boolean isBlocked(String key) {
        Entry e = attempts.get(key);
        if (e == null) {
            return false;
        }
        if (Instant.now().isAfter(e.windowStart().plus(WINDOW))) {
            attempts.remove(key);
            return false;
        }
        return e.failures() >= MAX_FAILURES;
    }

    public void recordFailure(String key) {
        Instant now = Instant.now();
        attempts.compute(key, (k, e) -> (e == null || now.isAfter(e.windowStart().plus(WINDOW)))
                ? new Entry(1, now)
                : new Entry(e.failures() + 1, e.windowStart()));
    }

    public void reset(String key) {
        attempts.remove(key);
    }
}
