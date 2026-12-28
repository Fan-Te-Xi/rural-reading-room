package cn.shuxiang.room.security;

import cn.shuxiang.room.exception.Problem;

import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;

/** 按来源和用户名统计最近五分钟的登录尝试。 */
public final class LoginAttemptLimiter {
    /** 最多同时记录多少组来源地址和用户名。 */
    private static final int MAX_KEYS = 4096;

    /** 统计登录尝试次数的时间范围，单位为秒。 */
    private static final int WINDOW_SECONDS = 300;

    /** 同一来源和用户名在统计时间内允许的最多尝试次数。 */
    private static final int MAX_ATTEMPTS = 8;

    /** 按来源地址和用户名保存最近的登录尝试时间。 */
    private final LinkedHashMap<String, ArrayDeque<Instant>> buckets = new LinkedHashMap<>();

    /** 记录一次登录尝试，超过次数限制时提示稍后再试。 */
    public synchronized void count(String key, Instant now) {
        if (buckets.size() >= MAX_KEYS && !buckets.containsKey(key))
            buckets.remove(buckets.keySet().iterator().next());
        var times = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        while (!times.isEmpty() && times.peekFirst().isBefore(now.minusSeconds(WINDOW_SECONDS)))
            times.removeFirst();
        if (times.size() >= MAX_ATTEMPTS)
            throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "登录尝试过多，请 5 分钟后重试");
        times.addLast(now);
    }

    /** 登录成功后清除该来源和用户名的失败计数。 */
    public synchronized void clear(String key) {
        buckets.remove(key);
    }
}
