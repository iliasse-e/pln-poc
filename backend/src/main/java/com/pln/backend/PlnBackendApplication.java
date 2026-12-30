package com.pln.backend;

import com.pln.backend.config.DossierProperties;
import com.pln.backend.config.StorageProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({StorageProperties.class, DossierProperties.class})
public class PlnBackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(PlnBackendApplication.class, args);
    }
}
