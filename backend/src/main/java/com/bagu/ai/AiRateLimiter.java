package com.bagu.ai;

import com.bagu.common.ApiException;
import com.bagu.config.AppProperties;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class AiRateLimiter {
    private static final DateTimeFormatter MINUTE_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

    private final AppProperties properties;
    private final ConcurrentHashMap<String, AtomicInteger> userMinuteCounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicInteger> userDayCounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicInteger> globalDayCounts = new ConcurrentHashMap<>();

    public AiRateLimiter(AppProperties properties) {
        this.properties = properties;
    }

    public void checkAndConsume(Long userId) {
        String today = LocalDate.now().toString();
        String minute = LocalDateTime.now().format(MINUTE_FMT);

        int globalLimit = properties.getAi().getGlobalPerDay();
        int userDayLimit = properties.getAi().getPerUserPerDay();
        int userMinLimit = properties.getAi().getPerUserPerMinute();

        AtomicInteger globalCounter = globalDayCounts.computeIfAbsent(today, k -> new AtomicInteger(0));
        if (globalLimit <= 0 || globalCounter.get() >= globalLimit) {
            throw ApiException.tooManyRequests("今日全站 AI 模拟额度已用完，您仍可正常抽题、查看解析和标记掌握度");
        }

        String userDayKey = userId + ":" + today;
        AtomicInteger userDayCounter = userDayCounts.computeIfAbsent(userDayKey, k -> new AtomicInteger(0));
        if (userDayLimit <= 0 || userDayCounter.get() >= userDayLimit) {
            throw ApiException.tooManyRequests("您今日的 AI 模拟额度已用完，仍可正常抽题和查看解析");
        }

        String userMinKey = userId + ":" + minute;
        AtomicInteger userMinCounter = userMinuteCounts.computeIfAbsent(userMinKey, k -> new AtomicInteger(0));
        if (userMinLimit <= 0 || userMinCounter.get() >= userMinLimit) {
            throw ApiException.tooManyRequests("AI 调用过于频繁，请稍等 1 分钟再试（正常刷题看解析不受影响）");
        }

        globalCounter.incrementAndGet();
        userDayCounter.incrementAndGet();
        userMinCounter.incrementAndGet();
    }

    public record QuotaStatus(
            int dailyLimit,
            int usedToday,
            int remainingToday,
            int costPerEvaluation,
            int costPerTutorMessage,
            int globalDailyLimit,
            int globalRemainingToday
    ) {}

    public QuotaStatus getQuotaStatus(Long userId) {
        String today = LocalDate.now().toString();
        int globalLimit = Math.max(0, properties.getAi().getGlobalPerDay());
        int userDayLimit = Math.max(0, properties.getAi().getPerUserPerDay());

        int globalUsed = globalDayCounts.getOrDefault(today, new AtomicInteger(0)).get();
        int userUsed = userDayCounts.getOrDefault(userId + ":" + today, new AtomicInteger(0)).get();
        int globalRemaining = Math.max(0, globalLimit - globalUsed);
        int userRemaining = Math.max(0, Math.min(userDayLimit - userUsed, globalRemaining));

        return new QuotaStatus(
                userDayLimit,
                userUsed,
                userRemaining,
                1,
                1,
                globalLimit,
                globalRemaining
        );
    }

    public void resetForTest() {
        userMinuteCounts.clear();
        userDayCounts.clear();
        globalDayCounts.clear();
    }
}
