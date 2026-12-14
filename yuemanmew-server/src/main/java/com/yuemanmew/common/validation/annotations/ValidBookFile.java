package com.yuemanmew.common.validation.annotations;

import com.yuemanmew.common.validation.ValidBookFileValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Entry-level pre-check for an uploaded book file: non-empty, whitelisted suffix and
 * size limit. Deep magic-bytes inspection stays in the service layer (FileMagicUtil).
 */
@Documented
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidBookFileValidator.class)
public @interface ValidBookFile {

    /**
     * Violation message used when the file is missing or empty.
     *
     * @return message
     */
    String message() default "上传文件不能为空";

    /**
     * Validation groups.
     *
     * @return groups
     */
    Class<?>[] groups() default {};

    /**
     * Payload classes.
     *
     * @return payload
     */
    Class<? extends Payload>[] payload() default {};
}
