package cn.shuxiang.room.security;

import cn.shuxiang.room.exception.Problem;

import java.nio.charset.StandardCharsets;

/** 创建账号和修改密码共用同一套密码规则。 */
public final class PasswordPolicy {
    /** 新密码至少需要的字符数。 */
    private static final int MIN_LENGTH = 10;

    /** 密码按 UTF-8 编码后允许的最大字节数。 */
    private static final int MAX_BYTES = 72;

    private PasswordPolicy() {}

    /** 除最小长度外，以 UTF-8 字节数检查 BCrypt 的输入上限，中文字符会占多个字节。 */
    public static void validate(String password) {
        Problem.check(
                password != null
                        && !password.isBlank()
                        && password.length() >= MIN_LENGTH
                        && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES,
                "密码至少 10 个字符，最多 72 个 UTF-8 字节");
    }
}
