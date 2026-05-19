package com.pan.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 用于统计异常频率（防止日志洪水）
    private static final ConcurrentHashMap<String, Long> exceptionCountMap = new ConcurrentHashMap<>();
    private static final long LOG_INTERVAL_MS = 60000; // 相同异常每60秒记录一次详细日志

    /**
     * 智能日志记录：高频异常只记录警告，低频异常记录详细信息
     */
    private void smartLog(String exceptionType, String message) {
        long now = System.currentTimeMillis();
        String key = exceptionType;
        
        Long lastLogTime = exceptionCountMap.get(key);
        if (lastLogTime == null || (now - lastLogTime) > LOG_INTERVAL_MS) {
            // 首次或超过间隔，记录详细信息并更新时间
            log.warn("{} [详细]: {}", exceptionType, message);
            exceptionCountMap.put(key, now);
        } else {
            // 高频异常，只记录简要信息
            log.debug("{} [高频忽略]", exceptionType);
        }
    }

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        log.error("业务异常: {}", e.getMessage());
        return Result.error(e);
    }

    @ExceptionHandler(RuntimeException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Result<Void> handleRuntimeException(RuntimeException e) {
        // 专门处理"用户未登录"等运行时异常，返回401而不是500
        if (e.getMessage() != null && e.getMessage().contains("未登录")) {
            log.warn("用户未登录: {}", e.getMessage());
            return Result.error(ErrorCode.UNAUTHORIZED.getCode(), ErrorCode.UNAUTHORIZED.getMessage());
        }
        // 其他运行时异常按系统异常处理
        log.error("运行时异常: {}", e.getMessage());
        return Result.error(ErrorCode.INTERNAL_ERROR.getCode(), ErrorCode.INTERNAL_ERROR.getMessage());
    }

    @ExceptionHandler(BadCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Result<Void> handleBadCredentialsException(BadCredentialsException e) {
        log.error("用户名或密码错误: {}", e.getMessage());
        return Result.error(ErrorCode.USERNAME_PASSWORD_ERROR.getCode(), ErrorCode.USERNAME_PASSWORD_ERROR.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleValidException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));
        log.error("参数校验异常: {}", message);
        return Result.error(ErrorCode.PARAM_ERROR.getCode(), message);
    }

    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleBindException(BindException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));
        log.error("参数绑定异常: {}", message);
        return Result.error(ErrorCode.PARAM_ERROR.getCode(), message);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e) {
        log.error("文件大小超出限制: {}", e.getMessage());
        return Result.error("文件大小超出限制");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public Result<Void> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException e) {
        // HTTP方法不支持通常是前端调用错误或恶意扫描，使用智能日志
        smartLog("HTTP方法不支持", e.getMessage());
        return Result.error(ErrorCode.PARAM_ERROR.getCode(), "请求方法不正确");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        // JSON解析错误通常是前端参数格式错误或恶意请求，使用智能日志
        smartLog("JSON解析错误", e.getMessage());
        return Result.error(ErrorCode.PARAM_ERROR.getCode(), "请求参数格式错误，请检查JSON格式");
    }

    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleAsyncRequestNotUsableException(AsyncRequestNotUsableException e) {
        // 客户端断开连接（如取消下载、网络中断），使用智能日志
        // 不返回响应，因为连接已断开
        smartLog("客户端断开连接", e.getMessage());
    }

    @ExceptionHandler(DisabledException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Void> handleDisabledException(DisabledException e) {
        log.warn("账号已被禁用: {}", e.getMessage());
        return Result.error(ErrorCode.ACCOUNT_DISABLED.getCode(), ErrorCode.ACCOUNT_DISABLED.getMessage());
    }

    @ExceptionHandler(LockedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Void> handleLockedException(LockedException e) {
        log.warn("账号已被锁定: {}", e.getMessage());
        return Result.error(ErrorCode.ACCOUNT_DISABLED.getCode(), "账号已被锁定，请联系管理员");
    }

    @ExceptionHandler(AccountStatusException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Void> handleAccountStatusException(AccountStatusException e) {
        log.warn("账号状态异常: {}", e.getMessage());
        return Result.error(ErrorCode.ACCOUNT_DISABLED.getCode(), "账号状态异常，请联系管理员");
    }

    @ExceptionHandler(AuthorizationDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Void> handleAuthorizationDeniedException(AuthorizationDeniedException e) {
        log.error("访问被拒绝: {}", e.getMessage());
        return Result.error(ErrorCode.FORBIDDEN.getCode(), "访问被拒绝");
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常: ", e);
        return Result.error(ErrorCode.INTERNAL_ERROR.getCode(), ErrorCode.INTERNAL_ERROR.getMessage());
    }
}
