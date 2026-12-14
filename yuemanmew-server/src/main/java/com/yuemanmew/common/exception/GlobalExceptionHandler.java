package com.yuemanmew.common.exception;

import com.yuemanmew.common.result.Result;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.common.trace.TraceContext;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ValidationException;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Converts all controller exceptions into the unified {@link Result} envelope.
 * Every response keeps HTTP status 200 in phase 0; business outcome is expressed by body code.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles business exceptions.
     *
     * @param exception business exception
     * @return failure result
     */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException exception) {
        log.warn("Business exception [traceId={}] code={} message={}", TraceContext.getTraceId(),
                exception.getResultCode().getCode(), exception.getMessage());
        return Result.fail(exception.getResultCode().getCode(), exception.getMessage());
    }

    /**
     * Handles bean validation failures.
     *
     * @param exception validation exception
     * @return PARAM_INVALID result
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Result<Void> handleValidation(Exception exception) {
        BindException bindException = (BindException) exception;
        String message = bindException.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = ResultCode.PARAM_INVALID.getMessage();
        }
        log.warn("Validation exception [traceId={}] message={}", TraceContext.getTraceId(), message);
        return Result.fail(ResultCode.PARAM_INVALID.getCode(), message);
    }

    /**
     * Handles constraint violations on method parameters.
     *
     * @param exception constraint violation exception
     * @return PARAM_INVALID result
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolation(ConstraintViolationException exception) {
        String message = exception.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = ResultCode.PARAM_INVALID.getMessage();
        }
        log.warn("Constraint violation [traceId={}] message={}", TraceContext.getTraceId(), message);
        return Result.fail(ResultCode.PARAM_INVALID.getCode(), message);
    }

    /**
     * Handles exceptions raised inside constraint validators. Hibernate Validator wraps
     * validator-thrown {@link BizException} into {@code ValidationException} (HV000028),
     * so the cause is unwrapped here to keep the 1002/1003 code semantics of the upload
     * entry pre-check.
     *
     * @param exception validation exception
     * @return unwrapped business result, or PARAM_INVALID for genuine validation failures
     */
    @ExceptionHandler(ValidationException.class)
    public Result<Void> handleValidatorException(ValidationException exception) {
        if (exception.getCause() instanceof BizException businessException) {
            return handleBizException(businessException);
        }
        log.warn("Validator exception [traceId={}] message={}", TraceContext.getTraceId(), exception.getMessage());
        return Result.fail(ResultCode.PARAM_INVALID);
    }

    /**
     * Handles type mismatch, missing parameters and unreadable request bodies.
     *
     * @param exception type or parameter exception
     * @return PARAM_INVALID result
     */
    @ExceptionHandler({MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class, HttpMessageNotReadableException.class})
    public Result<Void> handleTypeMismatch(Exception exception) {
        log.warn("Parameter exception [traceId={}] message={}", TraceContext.getTraceId(), exception.getMessage());
        return Result.fail(ResultCode.PARAM_INVALID);
    }

    /**
     * Handles multipart uploads exceeding the configured limit, keeping the
     * FILE_TOO_LARGE (1003) semantics instead of falling into the generic 9001 branch.
     *
     * @param exception multipart size exception
     * @return FILE_TOO_LARGE result
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUploadSize(MaxUploadSizeExceededException exception) {
        log.warn("Upload size exceeded [traceId={}] message={}", TraceContext.getTraceId(), exception.getMessage());
        return Result.fail(ResultCode.FILE_TOO_LARGE);
    }

    /**
     * Handles all remaining exceptions without leaking stack traces to the client.
     *
     * @param exception unexpected exception
     * @return INTERNAL_ERROR result
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleGeneric(Exception exception) {
        log.error("Unhandled exception [traceId={}]", TraceContext.getTraceId(), exception);
        return Result.fail(ResultCode.INTERNAL_ERROR);
    }
}
