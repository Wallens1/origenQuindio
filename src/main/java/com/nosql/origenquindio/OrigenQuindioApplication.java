package com.nosql.origenquindio;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OrigenQuindioApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrigenQuindioApplication.class, args);
    }
}
