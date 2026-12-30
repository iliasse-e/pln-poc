package com.pln.backend.web.exception;

import java.util.List;

public class PiecesIncompletesException extends RuntimeException {
    private final List<String> piecesManquantes;

    public PiecesIncompletesException(List<String> piecesManquantes) {
        super("Pièces obligatoires manquantes ou non validées : " + String.join(", ", piecesManquantes));
        this.piecesManquantes = List.copyOf(piecesManquantes);
    }

    public List<String> getPiecesManquantes() {
        return piecesManquantes;
    }
}
