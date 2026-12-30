package com.pln.backend.web.dto;

import com.pln.backend.domain.DecisionControle;
import jakarta.validation.constraints.NotNull;

public record ControlePieceRequest(@NotNull DecisionControle decision, String motif) {
}
