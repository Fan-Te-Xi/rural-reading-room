package cn.shuxiang.room.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 用户名和密码由表单提交。记录日志时只允许使用用户名。 WRITE_ONLY 表示 JSON 可以传入密码，但把对象转回 JSON 时会跳过密码字段。
 *
 * @param username 登录名，例如 librarian
 * @param password 本次输入的密码，用于和数据库中的密码摘要比对
 */
public record LoginRequest(
        @NotBlank @Size(max = 40) String username,
        @NotBlank @Size(max = 100) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
                String password) {}
