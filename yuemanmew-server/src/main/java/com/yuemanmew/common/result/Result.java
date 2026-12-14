package com.yuemanmew.common.result;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.yuemanmew.common.trace.TraceContext;
import java.io.Serial;
import java.io.Serializable;

/**
 * Unified JSON response envelope. Field order is contractually fixed.
 *
 * @param <T> payload type
 */
@JsonPropertyOrder({"code", "message", "data", "traceId"})
public class Result<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int code;
    private final String message;
    private final T data;
    private final String traceId;

    private Result(int code, String message, T data, String traceId) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = traceId;
    }

    /**
     * Creates a successful response.
     *
     * @param data payload, may be null
     * @param <T>  payload type
     * @return successful response
     */
    public static <T> Result<T> ok(T data) {
        return new Result<>(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), data,
                TraceContext.getTraceId());
    }

    /**
     * Creates a failure response from a known result code.
     *
     * @param resultCode result code
     * @param <T>        payload type
     * @return failure response
     */
    public static <T> Result<T> fail(ResultCode resultCode) {
        return new Result<>(resultCode.getCode(), resultCode.getMessage(), null, TraceContext.getTraceId());
    }

    /**
     * Creates a failure response from a code/message pair.
     *
     * @param code    business code
     * @param message human readable message
     * @param <T>     payload type
     * @return failure response
     */
    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null, TraceContext.getTraceId());
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }

    public String getTraceId() {
        return traceId;
    }
}
