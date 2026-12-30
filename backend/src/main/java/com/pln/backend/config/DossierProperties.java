package com.pln.backend.config;

import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pln.dossier")
public record DossierProperties(List<String> requiredPieceTypes) {
    public DossierProperties {
        requiredPieceTypes = requiredPieceTypes == null
                ? List.of()
                : requiredPieceTypes.stream()
                        .map(String::trim)
                        .filter(type -> !type.isEmpty())
                        .map(type -> type.toUpperCase(Locale.ROOT))
                        .distinct()
                        .toList();
        if (requiredPieceTypes.isEmpty()) {
            throw new IllegalArgumentException("Au moins un type de pièce obligatoire doit être configuré");
        }
    }
}
