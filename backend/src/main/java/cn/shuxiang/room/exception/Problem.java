package cn.shuxiang.room.exception;

import org.springframework.http.HttpStatus;

/** 可安全返回给使用人的业务异常，由 Errors 统一映射到 HTTP 状态码与提示信息。 */
public class Problem extends RuntimeException {
    /** 业务异常对应的 HTTP 状态码，例如 404 表示记录不存在。 */
    final HttpStatus status;

    public Problem(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    /** 单条查询找不到目标时返回 404，避免空对象继续参与业务判断。 */
    public static <T> T require(T record) {
        if (record == null) throw missing();
        return record;
    }

    /** 状态或版本匹配时应恰好写入一行，否则抛异常让事务回滚。 */
    public static void changed(int rows) {
        if (rows != 1) throw conflict("数据已变化，请刷新后重试");
    }

    /** 目标记录不存在或已被其他操作移除。 */
    public static Problem missing() {
        return new Problem(HttpStatus.NOT_FOUND, "记录不存在或已被移除");
    }

    /** 当前身份不具备操作权限。 */
    public static Problem denied() {
        return new Problem(HttpStatus.FORBIDDEN, "当前账号没有此操作权限");
    }

    /** 状态或版本已改变，提示使用人刷新后再决定是否重试。 */
    public static Problem conflict(String message) {
        return new Problem(HttpStatus.CONFLICT, message);
    }

    /** 断言输入满足业务条件。失败时中断请求，当前事务中的写入随之回滚。 */
    public static void check(boolean valid, String message) {
        if (!valid) throw new Problem(HttpStatus.BAD_REQUEST, message);
    }

    /** 断言当前账号可以执行指定动作，失败后返回 403。 */
    public static void allow(boolean allowed) {
        if (!allowed) throw denied();
    }
}
