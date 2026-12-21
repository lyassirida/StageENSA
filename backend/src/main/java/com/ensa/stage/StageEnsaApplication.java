package com.ensa.stage;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class StageEnsaApplication {
    public static void main(String[] args) {
        SpringApplication.run(StageEnsaApplication.class, args);
    }
}
