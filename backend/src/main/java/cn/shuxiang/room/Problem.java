package cn.shuxiang.room;

import org.springframework.http.HttpStatus;

public class Problem extends RuntimeException {
    final HttpStatus status;

    public Problem(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
    public static Problem missing() { return new Problem(HttpStatus.NOT_FOUND, "记录不存在或已被移除"); }
    public static Problem denied() { return new Problem(HttpStatus.FORBIDDEN, "当前账号没有此操作权限"); }
    public static Problem conflict(String message) { return new Problem(HttpStatus.CONFLICT, message); }
    public static void check(boolean valid, String message) {
        if (!valid) throw new Problem(HttpStatus.BAD_REQUEST, message);
    }
    public static void allow(boolean allowed) { if (!allowed) throw denied(); }
}
