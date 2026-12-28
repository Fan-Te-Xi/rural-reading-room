package cn.shuxiang.room.dto;

/** 普通接口统一返回状态码、成功或失败标记、提示文字和业务数据。 */
public record Result<T>(int code, String status, String message, T data) {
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
