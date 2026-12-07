package com.bagu;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import com.bagu.config.AppProperties;

@SpringBootApplication
@MapperScan("com.bagu")
@EnableAsync
@EnableConfigurationProperties(AppProperties.class)
public class BaguApplication {
    public static void main(String[] args) {
        SpringApplication.run(BaguApplication.class, args);
    }
}
