package com.yuemanmew.common.validation;

import com.yuemanmew.common.config.StorageProperties;
import com.yuemanmew.common.exception.BizException;
import com.yuemanmew.common.result.ResultCode;
import com.yuemanmew.common.validation.annotations.ValidBookFile;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Locale;
import org.springframework.web.multipart.MultipartFile;

/**
 * Validates an uploaded book file at the entry level: non-empty, suffix whitelist and
 * size limit taken from {@link StorageProperties}.
 *
 * <p>Suffix violations raise {@code FILE_TYPE_INVALID} (1002) and size violations raise
 * {@code FILE_TOO_LARGE} (1003) directly so that the error-code semantics of Docs/05 hold.
 * A missing or empty file simply fails validation and maps to {@code PARAM_INVALID} (1001)
 * through the standard binding-error handler.</p>
 */
public class ValidBookFileValidator implements ConstraintValidator<ValidBookFile, MultipartFile> {

    private final StorageProperties storageProperties;

    /**
     * Creates the validator.
     *
     * @param storageProperties upload limits
     */
    public ValidBookFileValidator(StorageProperties storageProperties) {
        this.storageProperties = storageProperties;
    }

    @Override
    public void initialize(ValidBookFile constraintAnnotation) {
        // All configuration comes from StorageProperties; no annotation attributes are read.
    }

    @Override
    public boolean isValid(MultipartFile value, ConstraintValidatorContext context) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        checkSuffix(value);
        checkSize(value);
        return true;
    }

    private void checkSuffix(MultipartFile file) {
        String fileName = file.getOriginalFilename();
        if (fileName == null || fileName.lastIndexOf('.') < 0) {
            throw new BizException(ResultCode.FILE_TYPE_INVALID);
        }
        String suffix = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        boolean allowed = storageProperties.getAllowedFormats().stream()
                .map(format -> format.toLowerCase(Locale.ROOT))
                .anyMatch(suffix::equals);
        if (!allowed) {
            throw new BizException(ResultCode.FILE_TYPE_INVALID);
        }
    }

    private void checkSize(MultipartFile file) {
        long maxBytes = storageProperties.getMaxUploadMb() * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw new BizException(ResultCode.FILE_TOO_LARGE);
        }
    }
}
