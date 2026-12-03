package com.quizlive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class QuizLiveApplication {
    public static void main(String[] args) {
        SpringApplication.run(QuizLiveApplication.class, args);
    }
}
