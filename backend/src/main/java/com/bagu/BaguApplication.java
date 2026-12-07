package com.bagu;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import com.bagu.config.AppProperties;

@SpringBootApplication
@MapperScan(value = "com.bagu", annotationClass = Mapper.class)
@EnableAsync
@EnableConfigurationProperties(AppProperties.class)
public class BaguApplication {
    public static void main(String[] args) {
        SpringApplication.run(BaguApplication.class, args);
    }
}
