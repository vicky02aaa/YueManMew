package com.yuemanmew.common;

import com.yuemanmew.common.controller.DebugController;
import com.yuemanmew.common.controller.HealthController;
import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.exception.GlobalExceptionHandler;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.common.trace.TraceIdFilter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** MockMvc tests for health, debug and global exception handling contract. */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new HealthController(), new DebugController(), new ProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new TraceIdFilter())
                .build();
    }

    @Test
    void healthReturnsUnifiedResultAndTraceHeader() throws Exception {
        String body = mockMvc.perform(get("/api/v1/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Trace-Id"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("成功"))
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.version").value("0.1.0"))
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        assertTrue(body.contains("\"code\":0"));
        assertTrue(body.contains("\"traceId\""));
    }

    @Test
    void bizExceptionMapsToFileTypeInvalid() throws Exception {
        mockMvc.perform(get("/api/v1/debug/biz-error").header("X-Trace-Id", "a".repeat(32)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Trace-Id", "a".repeat(32)))
                .andExpect(jsonPath("$.code").value(1002))
                .andExpect(jsonPath("$.message").value("文件类型不支持"))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.traceId").value("a".repeat(32)));
    }

    @Test
    void unknownExceptionMapsToInternalErrorWithoutStackTrace() throws Exception {
        String body = mockMvc.perform(get("/api/v1/debug/unknown-error"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Trace-Id"))
                .andExpect(jsonPath("$.code").value(9001))
                .andExpect(jsonPath("$.message").value("系统繁忙，请稍后重试"))
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        assertTrue(!body.contains("stackTrace"));
        assertTrue(!body.contains("IllegalStateException"));
        assertTrue(!body.contains("boom"));
    }

    @Test
    void validationAndTypeMismatchUseParamInvalid() throws Exception {
        mockMvc.perform(post("/probe/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1001))
                .andExpect(jsonPath("$.message", containsString("text")));

        mockMvc.perform(get("/probe/type/not-a-number"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1001));

        mockMvc.perform(get("/probe/missing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1001));
    }

    @Test
    void bodyHasNoUnexpectedFields() throws Exception {
        String body = mockMvc.perform(get("/api/v1/actuator/health"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(body.contains("\"data\""));
        assertTrue(body.indexOf("\"code\"") < body.indexOf("\"message\""));
        assertTrue(body.indexOf("\"message\"") < body.indexOf("\"data\""));
        assertTrue(body.indexOf("\"data\"") < body.indexOf("\"traceId\""));
        assertTrue(!body.contains("timestamp"));
    }

    @Test
    void maxUploadSizeExceededMapsToFileTooLarge() {
        com.yuemanmew.common.result.Result<Void> result = new GlobalExceptionHandler()
                .handleMaxUploadSize(new org.springframework.web.multipart.MaxUploadSizeExceededException(500L));
        assertTrue(result.getCode() == ResultCode.FILE_TOO_LARGE.getCode());
        assertTrue(result.getMessage().equals(ResultCode.FILE_TOO_LARGE.getMessage()));
    }

    /** Probe controller used only inside this test class. */
    @RestController
    static class ProbeController {

        @PostMapping("/probe/validate")
        public String validate(@Valid @RequestBody ProbeRequest request) {
            return request.getText();
        }

        @GetMapping("/probe/type/{number}")
        public String typed(@PathVariable int number) {
            return String.valueOf(number);
        }

        @GetMapping("/probe/missing")
        public String missing(@org.springframework.web.bind.annotation.RequestParam String required) {
            return required;
        }

        @GetMapping("/probe/biz")
        public String biz() {
            throw new BizException(ResultCode.BOOK_NOT_FOUND);
        }
    }

    /** Validation request fixture. */
    static class ProbeRequest {

        @NotBlank
        private String text;

        public String getText() {
            return text;
        }

        public void setText(String text) {
            this.text = text;
        }
    }
}
