package com.yuemanmew.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuemanmew.common.config.JacksonConfig;
import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.PageResult;
import com.yuemanmew.common.result.Result;
import com.yuemanmew.common.result.ResultCode;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for the unified response contract. */
class ResultTest {

    @Test
    void okCarriesSuccessCodeMessageAndPayload() throws Exception {
        MDC.put("traceId", "0123456789abcdef0123456789abcdef");
        try {
            Result<String> result = Result.ok("payload");
            assertEquals(0, result.getCode());
            assertEquals("成功", result.getMessage());
            assertEquals("payload", result.getData());
            assertEquals("0123456789abcdef0123456789abcdef", result.getTraceId());

            String json = new ObjectMapper().writeValueAsString(result);
            assertTrue(json.indexOf("\"code\"") < json.indexOf("\"message\""));
            assertTrue(json.indexOf("\"message\"") < json.indexOf("\"data\""));
            assertTrue(json.indexOf("\"data\"") < json.indexOf("\"traceId\""));
        } finally {
            MDC.clear();
        }
    }

    @Test
    void failUsesContractCodeAndMessage() {
        Result<?> result = Result.fail(ResultCode.FILE_TYPE_INVALID);
        assertEquals(1002, result.getCode());
        assertEquals("文件类型不支持", result.getMessage());
        assertNull(result.getData());
        assertNotNull(result.getTraceId());

        Result<?> custom = Result.fail(4003, "无权限访问");
        assertEquals(4003, custom.getCode());
        assertEquals("无权限访问", custom.getMessage());
    }

    @Test
    void resultCodeMappingIsFixed() {
        assertEquals(0, ResultCode.SUCCESS.getCode());
        assertEquals(1001, ResultCode.PARAM_INVALID.getCode());
        assertEquals(1003, ResultCode.FILE_TOO_LARGE.getCode());
        assertEquals(1004, ResultCode.FILE_UNSAFE.getCode());
        assertEquals(2001, ResultCode.BOOK_NOT_FOUND.getCode());
        assertEquals(3001, ResultCode.CONVERT_FAILED.getCode());
        assertEquals(4001, ResultCode.UNAUTHORIZED.getCode());
        assertEquals(4003, ResultCode.FORBIDDEN.getCode());
        assertEquals(9001, ResultCode.INTERNAL_ERROR.getCode());
        assertEquals(500, ResultCode.INTERNAL_ERROR.getHttpStatus());
        assertEquals(ResultCode.BOOK_NOT_FOUND, ResultCode.fromCode(2001));
        assertEquals(ResultCode.INTERNAL_ERROR, ResultCode.fromCode(12345));
    }

    @Test
    void pageResultKeepsNumericTotal() throws Exception {
        PageResult<String> page = PageResult.of(List.of("a", "b"), 42L, 1, 2);
        assertEquals(2, page.getList().size());
        assertEquals(42L, page.getTotal());
        assertEquals(1, page.getPageNum());
        assertEquals(2, page.getPageSize());

        String json = new ObjectMapper().writeValueAsString(Result.ok(page));
        assertTrue(json.contains("\"total\":42"));
    }

    @Test
    void bizExceptionCarriesResultCode() {
        BizException exception = new BizException(ResultCode.FILE_TYPE_INVALID);
        assertEquals(ResultCode.FILE_TYPE_INVALID, exception.getResultCode());
        assertEquals("文件类型不支持", exception.getMessage());
        BizException wrapped = new BizException(ResultCode.CONVERT_FAILED, "boom", new IllegalStateException());
        assertInstanceOf(IllegalStateException.class, wrapped.getCause());
    }

    @Test
    void jacksonUsesUtcIsoDates() throws Exception {
        ObjectMapper mapper = new JacksonConfig().objectMapper();
        String json = mapper.writeValueAsString(LocalDateTime.of(2025, 1, 2, 3, 4, 5));
        assertEquals("\"2025-01-02T03:04:05\"", json);
        assertEquals("UTC", mapper.getSerializationConfig().getTimeZone().getID());
        assertTrue(mapper.writeValueAsString(new java.util.Date(0L)).contains("+00:00"));
    }
}
