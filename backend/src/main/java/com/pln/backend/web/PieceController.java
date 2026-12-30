package com.pln.backend.web;

import com.pln.backend.domain.DecisionControle;
import com.pln.backend.service.DocumentDownload;
import com.pln.backend.service.PieceService;
import com.pln.backend.web.dto.ControlePieceRequest;
import com.pln.backend.web.dto.ControlePieceResponse;
import com.pln.backend.web.dto.PieceResponse;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class PieceController {
    private final PieceService pieceService;

    public PieceController(PieceService pieceService) {
        this.pieceService = pieceService;
    }

    @PostMapping(path = "/api/dossiers/{id}/pieces", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('GUICHETIER')")
    public PieceResponse uploadFirstVersion(@PathVariable UUID id, @RequestParam("file") MultipartFile file,
            @RequestParam String typePiece, Authentication authentication) {
        CurrentActor actor = CurrentActor.from(authentication, "GUICHETIER");
        return PieceResponse.from(pieceService.uploadFirstVersion(
                id, typePiece, file, actor.username(), actor.role()));
    }

    @PostMapping(path = "/api/pieces/{pieceId}/versions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('GUICHETIER')")
    public PieceResponse uploadNextVersion(@PathVariable UUID pieceId,
            @RequestParam("file") MultipartFile file, Authentication authentication) {
        CurrentActor actor = CurrentActor.from(authentication, "GUICHETIER");
        return PieceResponse.from(pieceService.uploadNextVersion(
                pieceId, file, actor.username(), actor.role()));
    }

    @PostMapping("/api/pieces/{pieceId}/verifier")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('NOTAIRE')")
    public ControlePieceResponse verify(@PathVariable UUID pieceId,
            @Valid @RequestBody ControlePieceRequest request,
            Authentication authentication) {
        CurrentActor actor = CurrentActor.from(authentication, "NOTAIRE");
        DecisionControle decision = request.decision();
        return ControlePieceResponse.from(
                pieceService.verify(pieceId, decision, request.motif(), actor.username(), actor.role()));
    }

    @GetMapping("/api/dossiers/{id}/pieces/{pieceId}/contenu")
    @PreAuthorize("hasAnyRole('NOTAIRE', 'ADMIN')")
    public ResponseEntity<InputStreamResource> download(@PathVariable UUID id, @PathVariable UUID pieceId,
            Authentication authentication) {
        CurrentActor actor = CurrentActor.from(authentication, "NOTAIRE", "ADMIN");
        DocumentDownload download = pieceService.openForDownload(
                id, pieceId, actor.username(), actor.role());
        MediaType mediaType = MediaType.parseMediaType(download.contentType());
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(download.filename(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(download.content()));
    }
}
