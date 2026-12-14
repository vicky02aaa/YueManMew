package com.yuemanmew.common.controller;

import com.yuemanmew.common.result.Result;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Health endpoint wrapped in the unified Result envelope. */
@RestController
@RequestMapping("/api/v1/actuator")
public class HealthController {

    private static final String VERSION = "0.1.0";

    /**
     * Returns liveness information using UTC time.
     *
     * @return successful result containing status, version and time
     */
    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("version", VERSION);
        data.put("time", LocalDateTime.now(ZoneOffset.UTC).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "Z");
        return Result.ok(data);
    }
}
