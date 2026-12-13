package com.kishkinda.smartattend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class SmartAttendApplication {
    public static void main(String[] args) {
        SpringApplication.run(SmartAttendApplication.class, args);
    }
}
