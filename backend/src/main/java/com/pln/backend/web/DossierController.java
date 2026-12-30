package com.pln.backend.web;

import com.pln.backend.domain.Dossier;
import com.pln.backend.web.dto.CreateDossierRequest;
import com.pln.backend.web.dto.DossierResponse;
import com.pln.backend.web.dto.RejetDossierRequest;
import com.pln.backend.service.DossierService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;

@RestController
@RequestMapping("/api/dossiers")
public class DossierController {
    private final DossierService dossierService;

    public DossierController(DossierService dossierService) {
        this.dossierService = dossierService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('GUICHETIER')")
    public DossierResponse create(@Valid @RequestBody(required = false) CreateDossierRequest request,
            Authentication authentication) {
        CurrentActor actor = CurrentActor.from(authentication, "GUICHETIER");
        String reference = request == null ? null : request.reference();
        return DossierResponse.from(dossierService.create(reference, actor.username(), actor.role()));
    }

    @PostMapping("/{id}/soumettre")
    @PreAuthorize("hasRole('GUICHETIER')")
    public DossierResponse submit(@PathVariable UUID id, Authentication authentication) {
        CurrentActor actor = CurrentActor.from(authentication, "GUICHETIER");
        return DossierResponse.from(dossierService.submit(id, actor.username(), actor.role()));
    }

    @PostMapping("/{id}/demander-complement")
    @PreAuthorize("hasRole('NOTAIRE')")
    public DossierResponse requestComplement(@PathVariable UUID id, Authentication authentication) {
        CurrentActor actor = CurrentActor.from(authentication, "NOTAIRE");
        return DossierResponse.from(dossierService.requestComplement(id, actor.username(), actor.role()));
    }

    @PostMapping("/{id}/valider")
    @PreAuthorize("hasRole('NOTAIRE')")
    public DossierResponse validate(@PathVariable UUID id, Authentication authentication) {
        CurrentActor actor = CurrentActor.from(authentication, "NOTAIRE");
        return DossierResponse.from(dossierService.validate(id, actor.username(), actor.role()));
    }

    @PostMapping("/{id}/rejeter")
    @PreAuthorize("hasRole('NOTAIRE')")
    public DossierResponse reject(@PathVariable UUID id, @Valid @RequestBody RejetDossierRequest request,
            Authentication authentication) {
        CurrentActor actor = CurrentActor.from(authentication, "NOTAIRE");
        Dossier dossier = dossierService.reject(id, request.motif(), actor.username(), actor.role());
        return DossierResponse.from(dossier);
    }
}
