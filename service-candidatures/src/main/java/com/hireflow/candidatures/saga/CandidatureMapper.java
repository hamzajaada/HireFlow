package com.hireflow.candidatures.saga;

import com.hireflow.candidatures.application.entite.Application;
import com.hireflow.candidatures.application.dto.DeclaredSkill;
import com.hireflow.contrat.commun.CandidaturePayload;
import java.util.List;

public final class CandidatureMapper {
    private CandidatureMapper() {}

    public static CandidaturePayload snapshot(Application a, List<DeclaredSkill> skills) {
        var competences = skills == null ? List.<CandidaturePayload.Competence>of() :
                skills.stream().map(c -> new CandidaturePayload.Competence(c.nom(), c.niveau())).toList();
        return new CandidaturePayload(a.getId(), a.getOfferId(), a.getCandidatEmail(), a.getCvUrl(),
                a.getLettreMotivation(), a.getDate(), competences, a.getStatut().name(), null, null, null, null);
    }
}
