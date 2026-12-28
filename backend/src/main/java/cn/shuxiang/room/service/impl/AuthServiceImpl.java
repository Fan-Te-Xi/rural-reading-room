package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.dto.auth.LoginRequest;
import cn.shuxiang.room.dto.auth.PasswordRequest;
import cn.shuxiang.room.dto.auth.SessionResponse;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.AppRoleMapper;
import cn.shuxiang.room.mapper.AuthMapper;
import cn.shuxiang.room.mapper.InstallInfoMapper;
import cn.shuxiang.room.mapper.MemberMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.security.LoginAttemptLimiter;
import cn.shuxiang.room.security.PasswordPolicy;
import cn.shuxiang.room.security.SecurityConfig;
import cn.shuxiang.room.service.AuthService;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** 登录认证、会话和密码管理。由 AuthController 传入已校验的参数。 */
@Service
public class AuthServiceImpl implements AuthService {
    private final AppRoleMapper roles;
    private final MemberMapper members;
    private final InstallInfoMapper installations;

    private final RoomSupport db;
    private final AuthMapper mapper;
    private final PasswordEncoder encoder;
    private final boolean demo;
    private final String dummy;

    /** 单实例内存计数器。每个来源和用户名组合保留最近五分钟的尝试，成功后清空。 */
    private final LoginAttemptLimiter attempts = new LoginAttemptLimiter();

    public AuthServiceImpl(
            AppRoleMapper roles,
            MemberMapper members,
            InstallInfoMapper installations,
            AuthMapper mapper,
            RoomSupport db,
            PasswordEncoder encoder,
            @Value("${room.demo}") boolean demo) {
        this.roles = roles;
        this.members = members;
        this.installations = installations;
        this.mapper = mapper;
        this.db = db;
        this.encoder = encoder;
        this.demo = demo;
        this.dummy = encoder.encode(UUID.randomUUID().toString());
    }

    /** 供启动脚本和运行检查使用，客户端只需要判断服务是否可用。 */
    @Override
    public Map<String, String> health() {
        if (installations.selectById(1) == null)
            throw new Problem(HttpStatus.SERVICE_UNAVAILABLE, "书屋正在初始化");
        return Map.of("status", "UP");
    }

    /** 首次打开或刷新页面时读取会话和书屋信息，同时取得下一次写操作需要的令牌。 */
    @Override
    public SessionResponse session(Actor actor, CsrfToken csrf) {
        return new SessionResponse(
                actor,
                csrf.getToken(),
                db.settings().getRoomName(),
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
        // 仅登录和改密时显式读取密码摘要。
        AppUser user =
                mapper.selectOne(
                        Wrappers.<AppUser>lambdaQuery()
                                .select(
                                        AppUser::getId,
                                        AppUser::getUsername,
                                        AppUser::getDisplayName,
                                        AppUser::getRoleCode,
                                        AppUser::getMemberId,
                                        AppUser::getAuthVersion,
                                        AppUser::getPasswordHash)
                                .eq(AppUser::getUsername, username)
                                .eq(AppUser::getActive, true));
        Actor actor = identity(user);
        // 没有对应账号时也执行一次密码比对，失败时统一返回相同提示。
        String hash = actor == null ? dummy : user.getPasswordHash();
        if (data.password().getBytes(StandardCharsets.UTF_8).length > 72
                || !encoder.matches(data.password(), hash)
                || actor == null) {
            throw new Problem(HttpStatus.UNAUTHORIZED, "账号或密码错误，或账号已停用");
        }
        attempts.clear(key);
        // 先作废登录前的会话，再为已验证的身份创建新会话。
        var old = request.getSession(false);
        if (old != null) old.invalidate();
        request.getSession(true)
                .setAttribute(
                        SecurityConfig.AUTH,
                        new SecurityConfig.Ticket(actor.id(), user.getAuthVersion()));
        db.audit(actor, "登录", username);
        return actor;
    }

    /** 会话版本失效或账号被停用时，不再恢复该身份。 */
    @Override
    public Actor restore(long id, long version) {
        return identity(
                mapper.selectOne(
                        Wrappers.<AppUser>lambdaQuery()
                                .eq(AppUser::getId, id)
                                .eq(AppUser::getAuthVersion, version)
                                .eq(AppUser::getActive, true)));
    }

    /** 登录和刷新会话都要核对绑定的借阅证与最新角色权限。 */
    private Actor identity(AppUser user) {
        if (user == null) return null;
        if (user.getMemberId() != null
                && !members.exists(
                        Wrappers.<Member>lambdaQuery()
                                .eq(Member::getId, user.getMemberId())
                                .eq(Member::getActive, true))) return null;
        var role = roles.selectById(user.getRoleCode());
        return role == null ? null : Actor.from(user, role);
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
        PasswordPolicy.validate(data.next());
        AppUser user =
                Problem.require(
                        mapper.selectOne(
                                Wrappers.<AppUser>lambdaQuery()
                                        .select(AppUser::getPasswordHash, AppUser::getAuthVersion)
                                        .eq(AppUser::getId, actor.id())
                                        .last("FOR UPDATE")));
        Problem.check(
                data.current().getBytes(StandardCharsets.UTF_8).length <= 72
                        && encoder.matches(data.current(), user.getPasswordHash()),
                "当前密码不正确");
        Problem.check(!data.current().equals(data.next()), "新密码与当前密码相同");
        Problem.changed(
                mapper.update(
                        Wrappers.<AppUser>lambdaUpdate()
                                .set(AppUser::getPasswordHash, encoder.encode(data.next()))
                                .setIncrBy(AppUser::getAuthVersion, 1)
                                .eq(AppUser::getId, actor.id())
                                .eq(AppUser::getAuthVersion, user.getAuthVersion())));
        db.audit(actor, "修改密码", actor.username());
        request.getSession().invalidate();
    }
}
