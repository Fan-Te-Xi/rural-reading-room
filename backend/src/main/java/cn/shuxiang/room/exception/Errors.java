package cn.shuxiang.room.exception;

import cn.shuxiang.room.dto.Result;

import org.slf4j.LoggerFactory;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * {@code @RestControllerAdvice} 统一处理控制器抛出的异常。 {@code @ExceptionHandler} 按异常类型选择处理方法，前端读取响应中的
 * message 给出提示。
 */
@RestControllerAdvice
public class Errors {
    /** 只把状态码和面向用户的说明写入响应，内部异常和 SQL 不发给浏览器。 */
    public static ResponseEntity<Result<Void>> error(int code, String message) {
        return ResponseEntity.status(code).body(Result.error(code, message));
    }

    /** 沿用业务层指定的状态码，例如权限不足、记录不存在或版本冲突。 */
    @ExceptionHandler(Problem.class)
    ResponseEntity<?> business(Problem e) {
        return error(e.status.value(), e.getMessage());
    }

    /** 将方法级鉴权失败转换为统一的拒绝访问提示。 */
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<?> denied() {
        return business(Problem.denied());
    }

    /** 把字段校验失败转换成表单能够显示的错误提示。 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> invalid(MethodArgumentNotValidException e) {
        var field = e.getBindingResult().getFieldError();
        return error(400, field == null ? "请检查填写内容" : "请检查字段 " + field.getField() + " 的格式或长度");
    }

    /** 处理不符合接口契约的参数、JSON 或日期格式。 */
    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class
    })
    ResponseEntity<?> badInput() {
        return error(400, "请求格式有误，请检查日期、数字和字段名称");
    }

    /** 把唯一键和引用约束冲突映射为 409，提醒用户核对编号和关联数据。 */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<?> duplicate() {
        return error(409, "记录重复或被其他数据引用，请检查编号、名称和关联信息");
    }

    /** 写入时遇到并发竞争，提示用户稍后重新查询并操作。 */
    @ExceptionHandler(ConcurrencyFailureException.class)
    ResponseEntity<?> busy() {
        return error(409, "记录正在被其他人处理，请稍后重试");
    }

    /** 统一处理找不到的资源。 */
    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<?> missing() {
        return business(Problem.missing());
    }

    /** 兜底记录服务端异常，返回不含内部细节的错误信息。 */
    @ExceptionHandler(Exception.class)
    ResponseEntity<?> other(Exception e) {
        if (e instanceof ErrorResponse response)
            return error(response.getStatusCode().value(), "请求不符合接口要求");
        LoggerFactory.getLogger(Errors.class).error("Unhandled request failure", e);
        return error(500, "系统暂时无法处理该请求，请稍后再试");
    }
}
