package com.example.exception;

import javax.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.example.utils.Result;

import java.util.stream.Collectors;

/**
 * 全局异常处理器
 * Global Exception Handler
 * 
 * 统一处理Controller层抛出的异常
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 处理自定义业务异常
     */
    @ExceptionHandler(CustomException.class)
    public Result<String> handleCustomException(CustomException e) {
        log.warn("业务异常: {}", e.getMsg());
        return Result.error(e.getMsg());
    }

    /**
     * 处理参数验证异常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<String> handleValidException(MethodArgumentNotValidException e) {
        BindingResult bindingResult = e.getBindingResult();
        String errorMsg = bindingResult.getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("参数验证失败: {}", errorMsg);
        return Result.error("参数验证失败: " + errorMsg);
    }

    /**
     * 处理参数类型不匹配异常（如 PathVariable/RequestParam 类型转换失败）
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<String> handleTypeMismatchException(MethodArgumentTypeMismatchException e) {
        String paramName = e.getName();
        Object value = e.getValue();
        String requiredType = e.getRequiredType() == null ? "目标类型" : e.getRequiredType().getSimpleName();
        log.warn("参数类型错误: parameter={}, value={}, requiredType={}", paramName, value, requiredType);
        return Result.error("参数类型错误: " + paramName + " 应为 " + requiredType);
    }

    /**
     * 处理权限不足异常（@PreAuthorize 校验失败）
     * 返回 HTTP 403
     */
    @ResponseStatus(HttpStatus.FORBIDDEN)
    @ExceptionHandler(AccessDeniedException.class)
    public Result<String> handleAccessDeniedException(AccessDeniedException e) {
        log.warn("权限不足: {}", e.getMessage());
        return Result.error("权限不足,无法执行此操作");
    }

    /**
     * 处理空指针异常
     */
    @ExceptionHandler(NullPointerException.class)
    public Result<String> handleNullPointerException(NullPointerException e) {
        log.error("空指针异常: ", e);
        return Result.error("系统异常,请联系管理员");
    }

    /**
     * 处理其他所有未捕获的异常
     */
    @ExceptionHandler(Exception.class)
    public Result<String> handleException(HttpServletRequest request, Exception e) {
        log.error("系统异常 [{}]: ", request.getRequestURI(), e);
        return Result.error("系统异常,请联系管理员");
    }
}
