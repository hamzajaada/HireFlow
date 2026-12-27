package com.hireflow.offres.saga;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
public class Reservation {
    @Id
    private Long applicationId;
    private Long offerId;
    private String correlationId;
    private String etat;

    boolean liberer() {
        if (!"ACQUISE".equals(etat)) {
            return false;
        }
        etat = "LIBEREE";
        return true;
    }

    Reservation(Long applicationId, Long offerId, String key, String etat) {
        this.applicationId = applicationId;
        this.offerId = offerId;
        this.correlationId = key;
        this.etat = etat;
    }
}
