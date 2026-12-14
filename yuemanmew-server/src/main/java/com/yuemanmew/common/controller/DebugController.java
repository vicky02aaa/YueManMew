package com.yuemanmew.common.controller;

import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Diagnostic endpoints for validating the exception contract. Never registered in prod. */
@RestController
@RequestMapping("/api/v1/debug")
@Profile({"dev", "test"})
public class DebugController {

    /**
     * Throws a business exception with code 1002.
     */
    @GetMapping("/biz-error")
    public void bizError() {
        throw new BizException(ResultCode.FILE_TYPE_INVALID);
    }

    /**
     * Throws an unexpected exception with code 9001 after global handling.
     */
    @GetMapping("/unknown-error")
    public void unknownError() {
        throw new IllegalStateException("boom");
    }
}
