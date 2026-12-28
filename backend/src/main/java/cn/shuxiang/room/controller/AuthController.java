package cn.shuxiang.room.controller;

import cn.shuxiang.room.dto.Result;
import cn.shuxiang.room.dto.auth.LoginRequest;
import cn.shuxiang.room.dto.auth.PasswordRequest;
import cn.shuxiang.room.dto.auth.SessionResponse;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 登录、退出和改密的入口。打开页面时先读会话，再决定显示登录框还是工作台。Cookie 帮服务器找到对应会话，密码摘要留在服务端。 */
@RestController
@RequestMapping("/api")
public class AuthController {
    /** 处理登录、退出、修改密码和查询登录状态的业务。 */
    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    /** 供启动脚本和运行检查使用，客户端只需要判断服务是否可用。 */
    @GetMapping("/health")
    public Result<Map<String, String>> health() {
        return Result.success(service.health());
    }

    /** 首次打开或刷新页面时读取会话和书屋信息，同时取得下一次写操作需要的令牌。 */
    @GetMapping("/auth/session")
    public Result<SessionResponse> session(@AuthenticationPrincipal Actor actor, CsrfToken csrf) {
        return Result.success(service.session(actor, csrf));
    }

    /** 按来源地址和用户名限制尝试次数。校验通过后替换旧会话，保存账号编号与凭据版本。 */
    @PostMapping("/auth/login")
    public Result<Actor> login(@Valid @RequestBody LoginRequest data, HttpServletRequest request) {
        return Result.success(service.login(data, request));
    }

    /** 使当前会话立即失效，并在操作日志中记下退出动作。 */
    @PostMapping("/auth/logout")
    public Result<Void> logout(@AuthenticationPrincipal Actor actor, HttpServletRequest request) {
        service.logout(actor, request);
        return Result.success();
    }

    /** 锁住本人账号核对旧密码，保存新摘要并递增版本，让所有旧登录重新验证身份。 */
    @PostMapping("/auth/password")
    public Result<Void> password(
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody PasswordRequest data,
            HttpServletRequest request) {
        service.password(actor, data, request);
        return Result.success();
    }
}
