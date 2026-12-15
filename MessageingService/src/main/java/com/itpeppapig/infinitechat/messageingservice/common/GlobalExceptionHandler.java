package com.itpeppapig.infinitechat.messageingservice.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 消息服务的统一异常处理。
 * <p>
 * 之前没有任何 Handler，业务校验失败（比如「不能领取自己发出的红包」）
 * 会直接冒成 500 + 网关的默认错误页，前端只能显示「HTTP 500」，
 * 用户完全不知道发生了什么。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ServiceException.class)
    public Result<?> handleServiceException(ServiceException e) {
        log.info("业务异常：{}", e.getMessage());
        return Result.UserError(40000, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public Result<?> handleIllegalArgument(IllegalArgumentException e) {
        log.info("参数异常：{}", e.getMessage());
        return Result.ValidError(e.getMessage());
    }

    @ExceptionHandler(Throwable.class)
    public Result<?> handleException(Throwable e) {
        log.error("未知异常：", e);
        return Result.ServerError(e.getMessage());
    }
}
