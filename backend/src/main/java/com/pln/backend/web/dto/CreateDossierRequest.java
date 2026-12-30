package com.pln.backend.web.dto;

import jakarta.validation.constraints.Size;

public record CreateDossierRequest(@Size(max = 64) String reference) {
}
