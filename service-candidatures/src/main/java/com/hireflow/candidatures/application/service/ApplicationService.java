package com.hireflow.candidatures.application.service;

import com.hireflow.candidatures.application.dto.ApplicationCard;
import com.hireflow.candidatures.application.dto.ApplicationRequest;
import com.hireflow.candidatures.application.dto.ApplicationResponse;
import com.hireflow.candidatures.application.dto.DeclaredSkill;
import com.hireflow.candidatures.application.entite.Application;
import com.hireflow.candidatures.application.enums.ApplicationStatus;
import com.hireflow.candidatures.application.messaging.ApplicationEventProducer;
import com.hireflow.candidatures.application.repository.ApplicationRepository;
import com.hireflow.candidatures.common.BusinessException;
import com.hireflow.candidatures.common.ResourceNotFoundException;
import com.hireflow.candidatures.common.StatusChange;
import com.hireflow.contrat.candidatures.CandidatureCreeeEvent;
import com.hireflow.candidatures.saga.CandidatureMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional
public class ApplicationService {

    private final com.hireflow.candidatures.lecture.CandidatureVueRepository vues;
    private final ApplicationRepository applications;
    private final com.hireflow.candidatures.saga.SagaPublisher saga;
    private final ApplicationEventProducer events;          // Kafka (sprint 2)
    private final ApplicationEventPublisher springEvents;   // fourni par Spring : pour le temps réel d'Abderahman

    private static String fingerprint(ApplicationRequest req) {
        try {
            var json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsBytes(req);
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(json));
        } catch (java.security.NoSuchAlgorithmException | com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private ApplicationResponse replay(Application app, String fingerprint) {
        if (!fingerprint.equals(app.getEmpreinte())) {
            throw new BusinessException("Cle deja utilisee pour un autre depot");
        }
        return ApplicationResponse.from(app);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse relireDepot(ApplicationRequest req, String key,
            org.springframework.dao.DataIntegrityViolationException conflict) {
        var app = applications.findByIdempotencyKey(key).orElseThrow(() -> conflict);
        return replay(app, fingerprint(req));
    }

    public ApplicationResponse deposer(ApplicationRequest req, String key) {
        String fingerprint = fingerprint(req);
        var existing = applications.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            return replay(existing.get(), fingerprint);
        }
        String email = req.candidatEmail().trim().toLowerCase(java.util.Locale.ROOT);
        if (applications.existsByOfferIdAndCandidatEmailIgnoreCase(req.offerId(), email)) {
            throw new BusinessException("Doublon offre et candidat");
        }
        Application app = applications.saveAndFlush(Application.builder()
                .idempotencyKey(key).empreinte(fingerprint)
                .statut(ApplicationStatus.EN_ATTENTE_CANDIDAT)
                .offerId(req.offerId()).candidatEmail(email).cvUrl(req.cvUrl())
                .lettreMotivation(req.lettreMotivation()).date(LocalDate.now()).build());
        var payload = CandidatureMapper.snapshot(app, req.competences());
        var vue = new com.hireflow.candidatures.lecture.CandidatureVue();
        vue.appliquer(payload, app.getStatut().name());
        vues.save(vue);
        saga.publish(CandidatureCreeeEvent.TOPIC, new CandidatureCreeeEvent(key, payload));
        return ApplicationResponse.from(app);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> findAll(Long offerId, ApplicationStatus statut) {
        return applications.findAll().stream()
                .filter(a -> offerId == null || a.getOfferId().equals(offerId))
                .filter(a -> statut == null || a.getStatut() == statut)
                .map(ApplicationResponse::from)
                .toList();
    }

    /** Données du Kanban : toutes les colonnes, même vides. */
    @Transactional(readOnly = true)
    public Map<ApplicationStatus, List<ApplicationCard>> pipeline(Long offerId) {
        Map<ApplicationStatus, List<ApplicationCard>> colonnes = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus s : ApplicationStatus.values()) {
            colonnes.put(s, new ArrayList<>());
        }
        applications.findAll().stream()
                .filter(a -> offerId == null || a.getOfferId().equals(offerId))
                .forEach(a -> colonnes.get(a.getStatut()).add(ApplicationCard.from(a)));
        return colonnes;
    }

    @Transactional(readOnly = true)
    public ApplicationResponse findById(Long id) {
        return ApplicationResponse.from(getEntity(id));
    }

    /** Décision du RH : RG6 à RG9. */
    public ApplicationResponse decider(Long id, ApplicationStatus decision) {
        if (decision != ApplicationStatus.RETENUE && decision != ApplicationStatus.REFUSEE) {
            throw new IllegalArgumentException("seules les décisions RETENUE ou REFUSEE sont acceptées");
        }
        Application app = getEntity(id);
        if (app.getStatut() != ApplicationStatus.EN_ENTRETIEN) {
            throw new BusinessException("Transition " + app.getStatut() + " -> " + decision
                    + " interdite : la candidature doit être EN_ENTRETIEN");
        }
        if (decision == ApplicationStatus.RETENUE
                && applications.existsByOfferIdAndStatut(app.getOfferId(), ApplicationStatus.RETENUE)) {
            throw new BusinessException("Un candidat est déjà retenu pour l'offre " + app.getOfferId());
        }
        ApplicationStatus avant = app.getStatut();
        app.setStatut(decision);
        springEvents.publishEvent(new StatusChange(id, avant, decision, LocalDateTime.now())); // temps réel
        if (decision == ApplicationStatus.RETENUE) {
            events.applicationAccepted(app);                // sprint 2 : prévient Hamza et Douae
        }
        return ApplicationResponse.from(app);
    }

    /** Appelé par Abderahman quand il planifie un entretien (RG10). Écrit ensemble au kick-off. */
    public Application passerEnEntretien(Long id) {
        Application app = getEntity(id);
        ApplicationStatus avant = app.getStatut();
        switch (avant) {
            case DEPOSEE -> app.setStatut(ApplicationStatus.EN_ENTRETIEN);
            case EN_ENTRETIEN -> { }                        // deuxième entretien : rien à changer
            default -> throw new BusinessException("La candidature " + id + " est déjà " + avant);
        }
        if (avant != app.getStatut()) {
            springEvents.publishEvent(new StatusChange(id, avant, app.getStatut(), LocalDateTime.now()));
        }
        return app;
    }

    /** Utilisé aussi par Abderahman. Écrit ensemble au kick-off. */
    public Application getEntity(Long id) {
        return applications.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidature " + id + " introuvable"));
    }
}
