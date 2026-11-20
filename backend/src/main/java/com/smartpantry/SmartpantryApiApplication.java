package com.smartpantry;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SmartpantryApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartpantryApiApplication.class, args);
    }
}
