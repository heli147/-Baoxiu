package com.example.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

/**
 * 全局异常处理：把各类异常统一转换为 {status, message} 形式的 JSON 响应。
 *
 * <p>业务异常（ResponseStatusException）沿用其状态码和原因；参数校验失败返回 400
 * 并在 fields 中给出字段级错误；未预期异常记录错误日志后返回 500，避免把堆栈暴露给前端。</p>
 */
@RestControllerAdvice
public class ApiErrors {
    private static final Logger LOG = LoggerFactory.getLogger(ApiErrors.class);

    /** 业务异常：如 401 未登录、403 无权限、404 资源不存在、409 状态冲突等。 */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, Object>> business(ResponseStatusException error) {
        String message = error.getReason() == null ? "请求失败" : error.getReason();
        return ResponseEntity.status(error.getStatusCode())
            .body(Map.of("status", error.getStatusCode().value(), "message", message));
    }

    /** 请求体字段校验失败（@Valid）：按字段名汇总第一条错误信息。 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> validation(MethodArgumentNotValidException error) {
        Map<String, String> fields = new LinkedHashMap<>();
        error.getBindingResult().getFieldErrors()
            .forEach(field -> fields.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return ResponseEntity.badRequest().body(Map.of("status", 400, "message", "输入校验失败", "fields", fields));
    }

    /** 请求体不是合法 JSON，或枚举值无法解析。 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> malformed() {
        return ResponseEntity.badRequest().body(Map.of("status", 400, "message", "请求体格式或枚举值不正确"));
    }

    /** 路径参数 / 查询参数类型不匹配（例如 id 传了非数字）。 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<Map<String, Object>> badParameter(MethodArgumentTypeMismatchException error) {
        return ResponseEntity.badRequest()
            .body(Map.of("status", 400, "message", "参数格式不正确：" + error.getName()));
    }

    /** 上传文件超过 spring.servlet.multipart 配置的大小限制。 */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, Object>> tooLarge() {
        return ResponseEntity.badRequest().body(Map.of("status", 400, "message", "上传文件超过 5MB 限制"));
    }

    /**
     * 兜底处理：Spring MVC 自带的 404/405 等异常按其自身状态码返回统一 JSON；
     * 其余未预期异常记录日志并返回 500。
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, Object>> unexpected(Exception error) {
        if (error instanceof ErrorResponse errorResponse) {
            int status = errorResponse.getStatusCode().value();
            String message = errorResponse.getBody().getDetail();
            return ResponseEntity.status(status)
                .body(Map.of("status", status, "message", message == null ? "请求处理失败" : message));
        }
        LOG.error("未处理的服务器异常", error);
        return ResponseEntity.status(500).body(Map.of("status", 500, "message", "服务器内部错误"));
    }
}
