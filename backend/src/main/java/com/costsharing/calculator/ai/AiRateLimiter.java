package com.costsharing.calculator.ai;

import com.costsharing.calculator.auth.CurrentAccount;
import com.costsharing.calculator.ledger.LedgerService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * AI 接口频控与音频大小保护：按账号限制每分钟/每日调用次数，防止连点误触或恶意刷接口导致模型费用暴涨。
 */
@Component
public class AiRateLimiter {

    private static final long MINUTE_WINDOW_MS = 60_000L;

    private final int perMinuteLimit;
    private final int perDayLimit;
    private final long maxAudioBytes;

    private final Map<Long, Deque<Long>> minuteBuckets = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> dailyBuckets = new ConcurrentHashMap<>();

    public AiRateLimiter(
            @Value("${ai.rate-limit.per-minute:12}") int perMinuteLimit,
            @Value("${ai.rate-limit.per-day:120}") int perDayLimit,
            @Value("${ai.rate-limit.max-audio-bytes:5242880}") long maxAudioBytes) {
        this.perMinuteLimit = Math.max(1, perMinuteLimit);
        this.perDayLimit = Math.max(1, perDayLimit);
        this.maxAudioBytes = Math.max(64 * 1024L, maxAudioBytes);
    }

    public void checkAudioSize(long sizeBytes) {
        if (sizeBytes <= 0) {
            throw new IllegalArgumentException("录音文件不能为空");
        }
        if (sizeBytes > maxAudioBytes) {
            long maxMb = Math.max(1, maxAudioBytes / (1024 * 1024));
            throw new IllegalArgumentException("录音文件过大（上限 " + maxMb + "MB），请缩短录音后重试");
        }
    }

    public void checkAndAcquire(String action) {
        Long accountId = CurrentAccount.id();
        long key = accountId != null ? accountId : 0L;
        checkAndAcquireForAccount(key, System.currentTimeMillis(), LocalDate.now(LedgerService.CHINA_ZONE), action);
    }

    void checkAndAcquireForAccount(long accountId, long nowMs, LocalDate today, String action) {
        Deque<Long> timestamps = minuteBuckets.computeIfAbsent(accountId, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && nowMs - timestamps.peekFirst() >= MINUTE_WINDOW_MS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= perMinuteLimit) {
                throw new IllegalArgumentException(
                        "AI 请求过于频繁，请稍后再试（每分钟最多 " + perMinuteLimit + " 次）");
            }

            String dayKey = accountId + ":" + today;
            AtomicInteger dayCounter = dailyBuckets.computeIfAbsent(dayKey, k -> new AtomicInteger(0));
            if (dayCounter.get() >= perDayLimit) {
                throw new IllegalArgumentException(
                        "今日 AI 使用次数已达上限（" + perDayLimit + " 次），请明天再试");
            }

            timestamps.addLast(nowMs);
            dayCounter.incrementAndGet();
        }
        cleanupOldDailyBuckets(today);
    }

    private void cleanupOldDailyBuckets(LocalDate today) {
        if (dailyBuckets.size() > 512) {
            String suffix = ":" + today;
            dailyBuckets.keySet().removeIf(k -> !k.endsWith(suffix));
        }
    }

    public long getMaxAudioBytes() {
        return maxAudioBytes;
    }
}
