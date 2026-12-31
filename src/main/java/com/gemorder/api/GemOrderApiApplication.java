package com.gemorder.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Boot application entry point for the GeM Order Extraction API.
 */
@SpringBootApplication
@EnableScheduling
public class GemOrderApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(GemOrderApiApplication.class, args);
    }
}
