package cn.shuxiang.room.dto.auth;

import jakarta.validation.constraints.*;

import java.util.*;

/** current 用于核验原密码，next 为待设置的新密码。两者都不写入审计内容。 */
public record PasswordRequest(
        @NotBlank @Size(max = 100) String current, @NotBlank @Size(max = 72) String next) {}
