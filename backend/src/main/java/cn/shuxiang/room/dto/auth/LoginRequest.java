package cn.shuxiang.room.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 登录时提交的账号信息，密码只允许传入。
 *
 * @param username 登录使用的用户名，例如 librarian
 * @param password 本次输入的密码，用于和数据库中的密码摘要比对
 */
public record LoginRequest(
        // 用户名。
        @NotBlank @Size(max = 40) String username,

        // 登录密码。
        @NotBlank @Size(max = 100) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
                String password) {}
