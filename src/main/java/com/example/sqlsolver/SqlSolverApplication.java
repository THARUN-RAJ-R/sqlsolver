package com.example.sqlsolver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;

@SpringBootApplication
public class SqlSolverApplication {
    public static void main(String[] args) {
        SpringApplication.run(SqlSolverApplication.class, args);
    }

    // Add this bean so Spring can inject RestTemplate
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
