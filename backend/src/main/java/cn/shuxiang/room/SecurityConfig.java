package cn.shuxiang.room;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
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

@Configuration
@EnableMethodSecurity
class SecurityConfig {
    static final String AUTH = "ROOM_USER";

    record Ticket(long id, long version) implements java.io.Serializable {}

    @Bean PasswordEncoder passwords() { return new BCryptPasswordEncoder(11); }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, Store db) throws Exception {
        return http
            .authorizeHttpRequests(registry -> registry
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/", "/index.html", "/assets/**",
                    "/logo.svg", "/countryside.svg").permitAll()
                .requestMatchers("/api/auth/session", "/api/auth/login", "/api/health", "/error").permitAll()
                .anyRequest().authenticated())
            .requestCache(cache -> cache.disable())
            .logout(logout -> logout.disable())
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req,res,cause) -> writeError(res,401,"请先登录或重新登录"))
                .accessDeniedHandler((req,res,cause) -> writeError(res,403,"操作未授权或页面已过期，请刷新")))
            .addFilterBefore(new OncePerRequestFilter() {
                @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                                         FilterChain chain) throws ServletException, IOException {
                    var session = request.getSession(false);
                    if (session != null && session.getAttribute(AUTH) instanceof Ticket ticket) {
                        // Re-read roles and credentials on every request to immediately revoke old sessions.
                        Row row = db.find(Actor.QUERY + " and u.id=? and u.auth_version=?", ticket.id(), ticket.version());
                        if (row != null) {
                            var actor = Actor.from(row);
                            var auth = UsernamePasswordAuthenticationToken.authenticated(actor, null,
                                actor.permissions().stream().map(SimpleGrantedAuthority::new).toList());
                            SecurityContextHolder.getContext().setAuthentication(auth);
                        } else {
                            session.removeAttribute(AUTH);
                        }
                    }
                    chain.doFilter(request, response);
                }
            }, AnonymousAuthenticationFilter.class)
            .build();
    }

    private static void writeError(HttpServletResponse res, int status, String message) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
