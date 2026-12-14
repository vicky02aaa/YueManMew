package com.yuemanmew.common.exception;

import com.yuemanmew.common.result.ResultCode;
import java.io.Serial;

/** Business exception carrying a contractually defined result code. */
public class BizException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final ResultCode resultCode;

    /**
     * Creates an exception with the standard message of the given code.
     *
     * @param resultCode result code
     */
    public BizException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.resultCode = resultCode;
    }

    /**
     * Creates an exception with a custom message.
     *
     * @param resultCode result code
     * @param message    custom message
     */
    public BizException(ResultCode resultCode, String message) {
        super(message);
        this.resultCode = resultCode;
    }

    /**
     * Creates an exception with a custom message and root cause.
     *
     * @param resultCode result code
     * @param message    custom message
     * @param cause      root cause
     */
    public BizException(ResultCode resultCode, String message, Throwable cause) {
        super(message, cause);
        this.resultCode = resultCode;
    }

    public ResultCode getResultCode() {
        return resultCode;
    }
}
