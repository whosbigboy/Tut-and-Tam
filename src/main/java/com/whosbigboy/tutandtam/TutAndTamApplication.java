package com.whosbigboy.tutandtam;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TutAndTamApplication {

    public static void main(String[] args) {
        SpringApplication.run(TutAndTamApplication.class, args);
    }
}
