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

@RestControllerAdvice
public class ApiErrors {
    private static final Logger LOG = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, Object>> business(ResponseStatusException error) {
        String message = error.getReason() == null ? "请求失败" : error.getReason();
        return ResponseEntity.status(error.getStatusCode())
            .body(Map.of("status", error.getStatusCode().value(), "message", message));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> validation(MethodArgumentNotValidException error) {
        Map<String, String> fields = new LinkedHashMap<>();
        error.getBindingResult().getFieldErrors()
            .forEach(field -> fields.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return ResponseEntity.badRequest().body(Map.of("status", 400, "message", "输入校验失败", "fields", fields));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> malformed() {
        return ResponseEntity.badRequest().body(Map.of("status", 400, "message", "请求体格式或枚举值不正确"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<Map<String, Object>> badParameter(MethodArgumentTypeMismatchException error) {
        return ResponseEntity.badRequest()
            .body(Map.of("status", 400, "message", "参数格式不正确：" + error.getName()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, Object>> tooLarge() {
        return ResponseEntity.badRequest().body(Map.of("status", 400, "message", "上传文件超过 5MB 限制"));
    }

    // 兜底：Spring MVC 自带的 404/405 等异常按其自身状态码返回统一 JSON；其余未预期异常记录日志并返回 500。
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