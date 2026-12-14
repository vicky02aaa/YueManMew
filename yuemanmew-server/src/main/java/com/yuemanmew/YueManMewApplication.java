package com.yuemanmew;

import com.yuemanmew.common.config.StorageProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/** YueManMew Spring Boot application entry point. */
@SpringBootApplication
@MapperScan("com.yuemanmew.module.**.mapper")
@EnableConfigurationProperties(StorageProperties.class)
public class YueManMewApplication {

    /**
     * Starts the application.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(YueManMewApplication.class, args);
    }
}
