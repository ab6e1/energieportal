package de.energieportal.shared;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Einfache Gleitfenster-Begrenzung je Schlüssel (z. B. "login:IP") gegen Brute-Force und Missbrauch
 * öffentlicher Formulare. In-Memory; bei mehreren Instanzen durch Redis o. Ä. ersetzen.
 */
@Component
public class RateLimiter {
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter() { this(Clock.systemUTC()); }
    RateLimiter(Clock clock) { this.clock = clock; }

    /** Wirft DomainException (429-Kategorie), wenn mehr als {@code max} Treffer im Fenster liegen. */
    public void check(String key, int max, long windowSeconds) {
        long now = clock.millis();
        long from = now - windowSeconds * 1000;
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < from) q.pollFirst();
            if (q.size() >= max) throw DomainException.tooManyRequests();
            q.addLast(now);
        }
        if (hits.size() > 100_000) hits.entrySet().removeIf(e -> e.getValue().isEmpty());
    }
}
