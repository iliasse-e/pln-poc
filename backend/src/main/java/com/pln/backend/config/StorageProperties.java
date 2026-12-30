package com.pln.backend.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pln.storage")
public record StorageProperties(Path basePath) {
}
