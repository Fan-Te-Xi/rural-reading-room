package cn.shuxiang.room.dto.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * current 用于核验原密码，next 为待设置的新密码。两者都不写入审计内容。 WRITE_ONLY 表示 JSON 可以传入密码，但把对象转回 JSON 时会跳过密码字段。
 *
 * @param current 正在使用的密码，防止他人趁账号未退出时直接改密
 * @param next 用户希望设置的新密码，校验通过后才保存摘要
 */
public record PasswordRequest(
        @NotBlank @Size(max = 100) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
                String current,
        @NotBlank @Size(max = 72) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
                String next) {}
