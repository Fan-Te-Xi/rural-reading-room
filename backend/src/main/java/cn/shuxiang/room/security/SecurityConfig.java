package cn.shuxiang.room.security;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.repository.Store;

import jakarta.servlet.*;
import jakarta.servlet.http.*;

import org.springframework.context.annotation.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * {@code @Configuration} 让 Spring 加载这里的安全配置。过滤器先从会话识别当前用户，{@code @EnableMethodSecurity} 再让控制器的 {@code @PreAuthorize}
 * 权限检查生效。
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    public static final String AUTH = "ROOM_USER";

    /** 会话仅记录账号编号及凭据版本，角色和有效状态每次请求都从数据库重新核对。 */
    public record Ticket(long id, long version) implements java.io.Serializable {}

    /** 登录比对与注册、改密共用同一个 BCrypt 编码器，强度参数为 11。 */
    @Bean
    PasswordEncoder passwords() {
        return new BCryptPasswordEncoder(11);
    }

    /** 明确公开页面与接口，保留 CSRF 防护。每次请求恢复当前身份，失效的凭据不再授予任何权限。 */
    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, Store db) throws Exception {
        return http.authorizeHttpRequests(
                        registry ->
                                registry.requestMatchers(
                                                org.springframework.http.HttpMethod.GET,
                                                "/",
                                                "/index.html",
                                                "/assets/**",
                                                "/logo.svg",
                                                "/countryside.svg")
                                        .permitAll()
                                        .requestMatchers(
                                                "/api/auth/session",
                                                "/api/auth/login",
                                                "/api/health",
                                                "/error")
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .requestCache(cache -> cache.disable())
                .logout(logout -> logout.disable())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .exceptionHandling(
                        e ->
                                e.authenticationEntryPoint(
                                                (req, res, cause) ->
                                                        writeError(res, 401, "请先登录或重新登录"))
                                        .accessDeniedHandler(
                                                (req, res, cause) ->
                                                        writeError(res, 403, "操作未授权或页面已过期，请刷新")))
                .addFilterBefore(
                        new OncePerRequestFilter() {
                            @Override
                            protected void doFilterInternal(
                                    HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
                                    throws ServletException, IOException {
                                var session = request.getSession(false);
                                if (session != null
                                        && session.getAttribute(AUTH) instanceof Ticket ticket) {
                                    // 每次请求都核对账号状态、凭据版本和最新角色权限，账号被停用后旧会话也无法再访问。
                                    Row row =
                                            db.find(
                                                    Actor.QUERY
                                                            + " and u.id=? and u.auth_version=?",
                                                    ticket.id(),
                                                    ticket.version());
                                    if (row != null) {
                                        // 把数据库中的权限代码转换为 Spring Security 权限，供方法上的 {@code @PreAuthorize} 检查。
                                        var actor = Actor.from(row);
                                        var auth =
                                                UsernamePasswordAuthenticationToken.authenticated(
                                                        actor,
                                                        null,
                                                        actor.permissions().stream()
                                                                .map(SimpleGrantedAuthority::new)
                                                                .toList());
                                        SecurityContextHolder.getContext().setAuthentication(auth);
                                    } else {
                                        session.removeAttribute(AUTH);
                                    }
                                }
                                chain.doFilter(request, response);
                            }
                        },
                        AnonymousAuthenticationFilter.class)
                .build();
    }

    /** 把过滤器中的认证或授权失败转换为前端能够直接显示的 JSON 提示。 */
    private static void writeError(HttpServletResponse res, int status, String message)
            throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
