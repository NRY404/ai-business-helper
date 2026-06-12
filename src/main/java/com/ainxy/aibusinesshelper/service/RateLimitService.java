package com.ainxy.aibusinesshelper.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimitService {

    private final RedisTemplate<String, Object> redisTemplate;

    @Value("${rate-limit.ai.qps:10}")
    private int qpsLimit;

    @Value("${rate-limit.ai.burst:20}")
    private int burstLimit;

    private static final String RATE_LIMIT_PREFIX = "rate:limit:ai:";

    public boolean tryAcquire(String userId) {
        String key = RATE_LIMIT_PREFIX + userId;
        
        Long current = redisTemplate.opsForValue().increment(key);
        if (current == 1) {
            redisTemplate.expire(key, 1, TimeUnit.SECONDS);
        }
        
        boolean allowed = current <= qpsLimit;
        if (!allowed) {
            log.warn("Rate limit exceeded for user: {}, current: {}, limit: {}", userId, current, qpsLimit);
        }
        
        return allowed;
    }

    public boolean tryAcquireWithBurst(String userId) {
        String key = RATE_LIMIT_PREFIX + userId;
        String burstKey = key + ":burst";
        
        long now = LocalDateTime.now().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        
        synchronized (this) {
            Long burstCount = (Long) redisTemplate.opsForValue().get(burstKey);
            if (burstCount == null) {
                burstCount = 0L;
            }
            
            if (burstCount >= burstLimit) {
                log.warn("Burst limit exceeded for user: {}, burst: {}, limit: {}", userId, burstCount, burstLimit);
                return false;
            }
            
            Long current = redisTemplate.opsForValue().increment(key);
            if (current == 1) {
                redisTemplate.expire(key, 1, TimeUnit.SECONDS);
            }
            
            if (current > qpsLimit) {
                redisTemplate.opsForValue().increment(burstKey);
                redisTemplate.expire(burstKey, 10, TimeUnit.SECONDS);
                
                if (burstCount + 1 > burstLimit) {
                    log.warn("Combined rate limit exceeded for user: {}", userId);
                    return false;
                }
            }
        }
        
        return true;
    }

    public void resetLimit(String userId) {
        String key = RATE_LIMIT_PREFIX + userId;
        String burstKey = key + ":burst";
        redisTemplate.delete(key);
        redisTemplate.delete(burstKey);
    }

    public long getRemaining(String userId) {
        String key = RATE_LIMIT_PREFIX + userId;
        Long current = (Long) redisTemplate.opsForValue().get(key);
        if (current == null) {
            current = 0L;
        }
        return Math.max(0, qpsLimit - current);
    }
}