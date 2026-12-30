package com.pln.backend.web;

import java.util.List;
import org.springframework.security.core.Authentication;

public record CurrentActor(String username, String role) {
    public static CurrentActor from(Authentication authentication, String... acceptedRoles) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalStateException("Authentification requise");
        }
        List<String> authorities = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .toList();
        for (String role : acceptedRoles) {
            if (List.of("GUICHETIER", "NOTAIRE", "ADMIN").contains(role)
                    && authorities.contains("ROLE_" + role)) {
                return new CurrentActor(authentication.getName(), role);
            }
        }
        throw new IllegalStateException("Aucun rôle PLN attendu associé à l'utilisateur");
    }
}
