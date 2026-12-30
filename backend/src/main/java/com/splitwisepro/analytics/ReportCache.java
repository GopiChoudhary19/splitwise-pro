package com.splitwisepro.analytics;

import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

import com.splitwisepro.balance.LedgerChanged;

/**
 * Keeps finished spending reports in Redis. A user's reports share one hash, so all of them can be dropped with a
 * single delete once an expense involving that user has been committed.
 */
@Component
public class ReportCache {

    private static final Duration TTL = Duration.ofMinutes(5);

    private final StringRedisTemplate redis;
    private final JsonMapper json;

    public ReportCache(StringRedisTemplate redis, JsonMapper json) {
        this.redis = redis;
        this.json = json;
    }

    public SpendingReport get(UUID userId, String report, Supplier<SpendingReport> calculate) {
        String cached = redis.<String, String>opsForHash().get(key(userId), report);
        if (cached != null) {
            return json.readValue(cached, SpendingReport.class);
        }
        SpendingReport calculated = calculate.get();
        redis.opsForHash().put(key(userId), report, json.writeValueAsString(calculated));
        redis.expire(key(userId), TTL);
        return calculated;
    }

    @TransactionalEventListener
    void onLedgerChanged(LedgerChanged event) {
        redis.delete(event.userIds().stream().map(ReportCache::key).toList());
    }

    private static String key(UUID userId) {
        return "spending-reports:" + userId;
    }
}
