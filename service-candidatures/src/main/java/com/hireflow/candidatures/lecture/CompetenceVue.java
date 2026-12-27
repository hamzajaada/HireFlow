package com.hireflow.candidatures.lecture;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "competence_candidature_vue")
@Getter
@NoArgsConstructor
public class CompetenceVue {
    @Id @GeneratedValue
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Long id;
    private String nom;
    private Integer niveau;

    public CompetenceVue(String nom, Integer niveau) {
        this.nom = nom;
        this.niveau = niveau;
    }
}
