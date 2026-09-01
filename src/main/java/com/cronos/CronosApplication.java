package com.cronos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CronosApplication {

    public static void main(String[] args) {
        SpringApplication.run(CronosApplication.class, args);
    }
}
