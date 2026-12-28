package cn.shuxiang.room.service;

import cn.shuxiang.room.dto.auth.LoginRequest;
import cn.shuxiang.room.dto.auth.PasswordRequest;
import cn.shuxiang.room.dto.auth.SessionResponse;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.security.Actor;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.security.web.csrf.CsrfToken;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** 登录认证业务接口。控制器依赖此接口，具体步骤和事务见 {@link cn.shuxiang.room.service.impl.AuthServiceImpl}。 */
public interface AuthService {
    /** 除最小长度外，以 UTF-8 字节数检查 BCrypt 的输入上限，中文字符会占多个字节。 */
    public static void passwordPolicy(String password) {
        Problem.check(
                password != null
                        && !password.isBlank()
                        && password.length() >= 10
                        && password.getBytes(StandardCharsets.UTF_8).length <= 72,
                "密码至少 10 个字符，最多 72 个 UTF-8 字节");
    }

    /** 供启动脚本和运行检查使用，客户端只需要判断服务是否可用。 */
    Map<String, String> health();

    /** 首次打开或刷新页面时读取会话和书屋信息，同时取得下一次写操作需要的令牌。 */
    SessionResponse session(Actor actor, CsrfToken csrf);

    /** 按来源地址和用户名限制尝试次数。校验通过后替换旧会话，保存账号编号与凭据版本。 */
    Actor login(LoginRequest data, HttpServletRequest request);

    /** 使当前会话立即失效，并在操作日志中记下退出动作。 */
    void logout(Actor actor, HttpServletRequest request);

    /** 锁住本人账号核对旧密码，保存新摘要并递增版本，让所有旧登录重新验证身份。 */
    void password(Actor actor, PasswordRequest data, HttpServletRequest request);
}
