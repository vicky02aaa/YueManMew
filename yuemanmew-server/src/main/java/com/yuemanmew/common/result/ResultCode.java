package com.yuemanmew.common.result;

import java.util.Arrays;

/** Business result codes. Values are part of the front-end contract and must not be changed. */
public enum ResultCode {
    SUCCESS(0, "成功", 200),
    PARAM_INVALID(1001, "参数校验失败", 400),
    FILE_TYPE_INVALID(1002, "文件类型不支持", 400),
    FILE_TOO_LARGE(1003, "文件过大", 400),
    FILE_UNSAFE(1004, "文件存在安全风险", 400),
    BOOK_NOT_FOUND(2001, "书籍不存在", 404),
    CONVERT_FAILED(3001, "格式转换失败", 500),
    UNAUTHORIZED(4001, "未登录或登录已失效", 401),
    FORBIDDEN(4003, "无权限访问", 403),
    INTERNAL_ERROR(9001, "系统繁忙，请稍后重试", 500);

    private final int code;
    private final String message;
    private final int httpStatus;

    ResultCode(int code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    /**
     * Resolves an enum constant by its numeric code.
     *
     * @param code numeric business code
     * @return matching code, or INTERNAL_ERROR for unknown values
     */
    public static ResultCode fromCode(int code) {
        return Arrays.stream(values())
                .filter(value -> value.code == code)
                .findFirst()
                .orElse(INTERNAL_ERROR);
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
