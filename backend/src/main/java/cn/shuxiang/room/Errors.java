package cn.shuxiang.room;

import java.util.Map;
import org.slf4j.LoggerFactory;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.ErrorResponse;

@RestControllerAdvice
class Errors {
    static ResponseEntity<Map<String,String>> error(int code, String message) {
        return ResponseEntity.status(code).body(Map.of("message", message));
    }

    @ExceptionHandler(Problem.class)
    ResponseEntity<?> business(Problem e) { return error(e.status.value(), e.getMessage()); }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<?> denied() { return business(Problem.denied()); }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> invalid(MethodArgumentNotValidException e) {
        var field = e.getBindingResult().getFieldError();
        return error(400, field == null ? "请检查填写内容" : "请检查字段 " + field.getField() + " 的格式或长度");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class})
    ResponseEntity<?> badInput() { return error(400, "请求格式有误，请检查日期、数字和字段名称"); }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<?> duplicate() { return error(409, "记录重复或被其他数据引用，请检查编号、名称和关联信息"); }

    @ExceptionHandler(ConcurrencyFailureException.class)
    ResponseEntity<?> busy() { return error(409, "记录正在被其他人处理，请稍后重试"); }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<?> missing() { return business(Problem.missing()); }

    @ExceptionHandler(Exception.class)
    ResponseEntity<?> other(Exception e) {
        if (e instanceof ErrorResponse response) return error(response.getStatusCode().value(), "请求不符合接口要求");
        LoggerFactory.getLogger(Errors.class).error("Unhandled request failure", e);
        return error(500, "系统暂时无法处理该请求，请稍后再试");
    }
}
