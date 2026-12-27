package com.hireflow.talents.messaging;

import com.hireflow.talents.dto.ApplicationAcceptedEvent;
import com.hireflow.talents.service.OnboardingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ApplicationAcceptedListener {

    private final OnboardingService onboardingService;

    public void onAccepted(ApplicationAcceptedEvent e) {
        onboardingService.embaucher(e);                                 // statut EMBAUCHE + email simulé
    }
}
