package com.hzb.tutoring;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@MapperScan("com.hzb.tutoring.mapper")
public class TutoringApplication {
    public static void main(String[] args) {
        SpringApplication.run(TutoringApplication.class, args);
    }
}

