package cn.shuxiang.room.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改密码时提交的原密码和新密码，两个字段都只允许传入。
 *
 * @param current 正在使用的密码，防止他人趁账号未退出时直接改密
 * @param next 用户希望设置的新密码，校验通过后才保存摘要
 */
public record PasswordRequest(
        // 当前使用的密码。
        @NotBlank @Size(max = 100) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
                String current,

        // 准备设置的新密码。
        @NotBlank @Size(max = 72) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
                String next) {}
