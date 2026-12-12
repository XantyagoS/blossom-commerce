package com.blossom.commerce;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BlossomCommerceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BlossomCommerceApplication.class, args);
    }
}
