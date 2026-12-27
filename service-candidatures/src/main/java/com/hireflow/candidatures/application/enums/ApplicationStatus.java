package com.hireflow.candidatures.application.enums;

/**
 * Cycle de vie d'une candidature : DEPOSEE -> EN_ENTRETIEN -> RETENUE ou REFUSEE.
 * Le statut n'avance que dans un sens.
 */
public enum ApplicationStatus {
    EN_ATTENTE_CANDIDAT, EN_ATTENTE_PLACE, ANNULEE, DEPOSEE, EN_ENTRETIEN, RETENUE, REFUSEE
}
