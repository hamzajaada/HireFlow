package com.hireflow.candidatures.lecture;

import com.hireflow.candidatures.common.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class DetailController {
    private final CandidatureVueRepository vues;

    @GetMapping("/applications/{id}/detail")
    @Transactional(readOnly = true)
    public CandidatureVue detail(@PathVariable Long id) {
        return vues.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("Fiche de depot " + id + " introuvable"));
    }
}
