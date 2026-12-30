package com.pln.backend.web.dto;

import jakarta.validation.constraints.NotBlank;

public record RejetDossierRequest(@NotBlank String motif) {
}
