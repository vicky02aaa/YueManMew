package com.yuemanmew.common.validation;

import com.yuemanmew.common.config.StorageProperties;
import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.common.validation.annotations.ValidBookFile;
import java.lang.annotation.Annotation;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Entry-level pre-check contract: non-empty, suffix whitelist, size limit. */
class ValidBookFileValidatorTest {

    private static final long MB = 1024L * 1024L;

    private ValidBookFileValidator validator;

    @BeforeEach
    void setUp() {
        StorageProperties props = new StorageProperties();
        props.setMaxUploadMb(2);
        validator = new ValidBookFileValidator(props);
        validator.initialize(annotation());
    }

    @Test
    void nullOrEmptyFileFailsValidation() {
        assertFalse(validator.isValid(null, null));
        assertFalse(validator.isValid(new MockMultipartFile("file", "empty.epub", null, new byte[0]), null));
    }

    @Test
    void whitelistedSuffixAndSizePass() {
        MockMultipartFile file = new MockMultipartFile("file", "book.epub", "application/epub+zip",
                "content".getBytes(StandardCharsets.UTF_8));
        assertTrue(validator.isValid(file, null));
    }

    @Test
    void suffixIsCaseInsensitive() {
        MockMultipartFile file = new MockMultipartFile("file", "Book.PDF", "application/pdf",
                "content".getBytes(StandardCharsets.UTF_8));
        assertTrue(validator.isValid(file, null));
    }

    @Test
    void nonWhitelistedSuffixThrowsFileTypeInvalid() {
        MockMultipartFile file = new MockMultipartFile("file", "malware.exe", null,
                "MZ".getBytes(StandardCharsets.UTF_8));
        BizException exception = assertThrows(BizException.class, () -> validator.isValid(file, null));
        assertEquals(ResultCode.FILE_TYPE_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void missingSuffixThrowsFileTypeInvalid() {
        MockMultipartFile file = new MockMultipartFile("file", "noext", null,
                "content".getBytes(StandardCharsets.UTF_8));
        BizException exception = assertThrows(BizException.class, () -> validator.isValid(file, null));
        assertEquals(ResultCode.FILE_TYPE_INVALID.getCode(), exception.getResultCode().getCode());
    }

    @Test
    void oversizeFileThrowsFileTooLarge() {
        MockMultipartFile file = new MockMultipartFile("file", "big.pdf", "application/pdf", new byte[3 * 1024 * 1024]);
        BizException exception = assertThrows(BizException.class, () -> validator.isValid(file, null));
        assertEquals(ResultCode.FILE_TOO_LARGE.getCode(), exception.getResultCode().getCode());
    }

    private ValidBookFile annotation() {
        return (ValidBookFile) Proxy.newProxyInstance(ValidBookFile.class.getClassLoader(),
                new Class<?>[]{ValidBookFile.class},
                (proxy, method, args) -> method.getDefaultValue());
    }
}
