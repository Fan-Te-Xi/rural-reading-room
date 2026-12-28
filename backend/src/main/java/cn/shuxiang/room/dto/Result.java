package cn.shuxiang.room.dto;

/**
 * 普通接口统一使用的返回格式。
 *
 * @param <T> 返回的业务数据类型，无数据时使用 Void
 * @param code 与 HTTP 响应对应的数字状态码，例如 200 或 401
 * @param status 操作是否成功，取值为 success 或 error
 * @param message 成功时给出操作提示，失败时说明原因
 * @param data 具体业务结果，例如登录用户信息或借阅记录
 */
public record Result<T>(
        // 状态码，成功时为 200，失败时为对应的错误码。
        int code,

        // 操作结果，success 表示成功，error 表示失败。
        String status,

        // 显示给用户的提示信息。
        String message,

        // 接口返回的业务数据，失败或无需返回数据时为空。
        T data) {
    /** 查询或新增成功时，把返回的数据放进 data。 */
    public static <T> Result<T> success(T data) {
        return new Result<>(200, "success", "操作成功", data);
    }

    /** 删除、签到等操作成功时无需附带业务数据。 */
    public static Result<Void> success() {
        return success(null);
    }

    /** 失败时保留 HTTP 错误码和具体原因，便于前端提示用户。 */
    public static Result<Void> error(int code, String message) {
        return new Result<>(code, "error", message, null);
    }
}
