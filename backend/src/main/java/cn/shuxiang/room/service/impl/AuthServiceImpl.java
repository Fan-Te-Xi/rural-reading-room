package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.auth.LoginRequest;
import cn.shuxiang.room.dto.auth.PasswordRequest;
import cn.shuxiang.room.dto.auth.SessionResponse;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.AuthMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.security.SecurityConfig;
import cn.shuxiang.room.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

/** 登录认证、会话和密码管理。由 AuthController 传入已校验的参数。 */
@Service
public class AuthServiceImpl implements AuthService {
    private final RoomSupport db;
    private final AuthMapper mapper;
    private final PasswordEncoder encoder;
    private final boolean demo;
    private final String dummy;

    /** 单实例内存计数器。每个来源和用户名组合保留最近五分钟的尝试，成功后清空。 */
    private final LoginWindow attempts = new LoginWindow();

    public AuthServiceImpl(
            AuthMapper mapper,
            RoomSupport db,
            PasswordEncoder encoder,
            @Value("${room.demo}") boolean demo) {
        this.mapper = mapper;
        this.db = db;
        this.encoder = encoder;
        this.demo = demo;
        this.dummy = encoder.encode(UUID.randomUUID().toString());
    }

    /** 供启动脚本和运行检查使用，客户端只需要判断服务是否可用。 */
    @Override
    public Map<String, String> health() {
        if (mapper.installationCount() != 1)
            throw new Problem(HttpStatus.SERVICE_UNAVAILABLE, "书屋正在初始化");
        return Map.of("status", "UP");
    }

    /** 首次打开或刷新页面时读取会话和书屋信息，同时取得下一次写操作需要的令牌。 */
    @Override
    public SessionResponse session(Actor actor, CsrfToken csrf) {
        return new SessionResponse(
                actor,
                csrf.getToken(),
                db.settings().str("roomName"),
                demo,
                db.today().toString(),
                db.now().toString());
    }

    /** 按来源地址和用户名限制尝试次数。校验通过后替换旧会话，保存账号编号与凭据版本。 */
    @Override
    public Actor login(LoginRequest data, HttpServletRequest request) {
        String username = data.username().strip().toLowerCase(Locale.ROOT);
        String key = request.getRemoteAddr() + "|" + username;
        attempts.count(key, db.instant());
        Row row = mapper.login(username);
        // 没有对应账号时也执行一次密码比对，失败时统一返回相同提示。
        String hash = row == null ? dummy : row.str("passwordHash");
        if (data.password().getBytes(StandardCharsets.UTF_8).length > 72
                || !encoder.matches(data.password(), hash)
                || row == null) {
            throw new Problem(HttpStatus.UNAUTHORIZED, "账号或密码错误，或账号已停用");
        }
        attempts.clear(key);
        Actor actor = Actor.from(row);
        // 先作废登录前的会话，再为已验证的身份创建新会话。
        var old = request.getSession(false);
        if (old != null) old.invalidate();
        request.getSession(true)
                .setAttribute(
                        SecurityConfig.AUTH,
                        new SecurityConfig.Ticket(actor.id(), row.num("authVersion")));
        db.audit(actor, "登录", username);
        return actor;
    }

    /** 使当前会话立即失效，并在操作日志中记下退出动作。 */
    @Override
    public void logout(Actor actor, HttpServletRequest request) {
        request.getSession().invalidate();
        db.audit(actor, "退出登录", actor.username());
    }

    /** 锁住本人账号核对旧密码，保存新摘要并递增版本，让所有旧登录重新验证身份。 */
    @Transactional
    @Override
    public void password(Actor actor, PasswordRequest data, HttpServletRequest request) {
        AuthService.passwordPolicy(data.next());
        Row row = Problem.require(mapper.lockPassword(actor.id()));
        Problem.check(
                data.current().getBytes(StandardCharsets.UTF_8).length <= 72
                        && encoder.matches(data.current(), row.str("passwordHash")),
                "当前密码不正确");
        Problem.check(!data.current().equals(data.next()), "新密码与当前密码相同");
        Problem.changed(mapper.changePassword(encoder.encode(data.next()), actor.id()));
        db.audit(actor, "修改密码", actor.username());
        request.getSession().invalidate();
    }

    static class LoginWindow {
        private final LinkedHashMap<String, ArrayDeque<Instant>> buckets = new LinkedHashMap<>();

        synchronized void count(String key, Instant now) {
            if (buckets.size() >= 4096 && !buckets.containsKey(key))
                buckets.remove(buckets.keySet().iterator().next());
            var times = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
            while (!times.isEmpty() && times.peekFirst().isBefore(now.minusSeconds(300)))
                times.removeFirst();
            if (times.size() >= 8)
                throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "登录尝试过多，请 5 分钟后重试");
            times.addLast(now);
        }

        synchronized void clear(String key) {
            buckets.remove(key);
        }
    }
}
