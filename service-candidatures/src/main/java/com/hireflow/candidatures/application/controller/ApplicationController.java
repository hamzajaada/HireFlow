package com.hireflow.candidatures.application.controller;

import com.hireflow.candidatures.application.dto.ApplicationCard;
import com.hireflow.candidatures.application.dto.ApplicationRequest;
import com.hireflow.candidatures.application.dto.ApplicationResponse;
import com.hireflow.candidatures.application.dto.StatusChangeRequest;
import com.hireflow.candidatures.application.enums.ApplicationStatus;
import com.hireflow.candidatures.application.service.ApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/applications")
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationService service;

    @PostMapping
    public org.springframework.http.ResponseEntity<ApplicationResponse> deposer(
            @org.springframework.web.bind.annotation.RequestHeader("idempotencyKey") String key,
            @Valid @RequestBody ApplicationRequest req) {
        if (key.isBlank() || key.length() > 255) {
            throw new IllegalArgumentException("idempotencyKey invalide");
        }
        ApplicationResponse result;
        try {
            result = service.deposer(req, key);
        } catch (org.springframework.dao.DataIntegrityViolationException conflict) {
            // Un autre POST peut avoir valide la meme cle pendant la premiere transaction.
            result = service.relireDepot(req, key, conflict);
        }
        return org.springframework.http.ResponseEntity.accepted()
                .location(java.net.URI.create("/applications/" + result.id())).body(result);
    }

    @GetMapping
    public List<ApplicationResponse> list(@RequestParam(required = false) Long offerId,
                                          @RequestParam(required = false) ApplicationStatus statut) {
        return service.findAll(offerId, statut);
    }

    /** Le Kanban (sprint 2). Spring préfère le chemin fixe /pipeline à /{id}. */
    @GetMapping("/pipeline")
    public Map<ApplicationStatus, List<ApplicationCard>> pipeline(@RequestParam(required = false) Long offerId) {
        return service.pipeline(offerId);
    }

    @GetMapping("/{id}")
    public ApplicationResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PatchMapping("/{id}/status")
    public ApplicationResponse decider(@PathVariable Long id, @Valid @RequestBody StatusChangeRequest req) {
        return service.decider(id, req.statut());
    }
}
