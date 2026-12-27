package cn.shuxiang.room.dto.auth;

import jakarta.validation.constraints.*;

import java.util.*;

/** 用户名和密码由表单提交。记录日志时只允许使用用户名。 */
public record LoginRequest(
        @NotBlank @Size(max = 40) String username, @NotBlank @Size(max = 100) String password) {}
