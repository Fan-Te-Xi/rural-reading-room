package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.auth.LoginRequest;
import cn.shuxiang.room.dto.auth.PasswordRequest;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.security.SecurityConfig;
import cn.shuxiang.room.vo.SessionResponse;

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
public class AuthService {
    private final Store db;
    private final PasswordEncoder encoder;
    private final boolean demo;
    private final String dummy;

    /** 单实例内存计数器。每个来源和用户名组合保留最近五分钟的尝试，成功后清空。 */
    private final LoginWindow attempts = new LoginWindow();

    AuthService(Store db, PasswordEncoder encoder, @Value("${room.demo}") boolean demo) {
        this.db = db;
        this.encoder = encoder;
        this.demo = demo;
        this.dummy = encoder.encode(UUID.randomUUID().toString());
    }

    /** 供启动脚本和运行检查使用，客户端只需要判断服务是否可用。 */
    public Map<String, String> health() {
        if (db.count("select count(*) from install_info where id=1") != 1)
            throw new Problem(HttpStatus.SERVICE_UNAVAILABLE, "书屋正在初始化");
        return Map.of("status", "UP");
    }

    /** 首次打开或刷新页面时读取会话和书屋信息，同时取得下一次写操作需要的令牌。 */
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
    public Actor login(LoginRequest data, HttpServletRequest request) {
        String username = data.username().strip().toLowerCase(Locale.ROOT);
        String key = request.getRemoteAddr() + "|" + username;
        attempts.count(key, db.instant());
        Row row =
                db.find(
                        Actor.QUERY.replace("select u.id", "select u.password_hash,u.id")
                                + " and u.username=?",
                        username);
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
    public void logout(Actor actor, HttpServletRequest request) {
        request.getSession().invalidate();
        db.audit(actor, "退出登录", actor.username());
    }

    /** 除最小长度外，以 UTF-8 字节数检查 BCrypt 的输入上限，中文字符会占多个字节。 */
    public static void passwordPolicy(String password) {
        Problem.check(
                password != null
                        && !password.isBlank()
                        && password.length() >= 10
                        && password.getBytes(StandardCharsets.UTF_8).length <= 72,
                "密码至少 10 个字符，最多 72 个 UTF-8 字节");
    }

    /** 锁住本人账号核对旧密码，保存新摘要并递增版本，让所有旧登录重新验证身份。 */
    @Transactional
    public void password(Actor actor, PasswordRequest data, HttpServletRequest request) {
        passwordPolicy(data.next());
        Row row = db.one("select password_hash from app_user where id=? for update", actor.id());
        Problem.check(
                data.current().getBytes(StandardCharsets.UTF_8).length <= 72
                        && encoder.matches(data.current(), row.str("passwordHash")),
                "当前密码不正确");
        Problem.check(!data.current().equals(data.next()), "新密码与当前密码相同");
        db.change(
                "update app_user set password_hash=?,auth_version=auth_version+1 where id=?",
                encoder.encode(data.next()),
                actor.id());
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
