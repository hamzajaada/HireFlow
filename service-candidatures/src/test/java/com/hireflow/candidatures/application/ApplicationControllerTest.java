package com.hireflow.candidatures.application;

import com.hireflow.candidatures.application.controller.ApplicationController;
import com.hireflow.candidatures.application.enums.ApplicationStatus;
import com.hireflow.candidatures.application.service.ApplicationService;
import com.hireflow.candidatures.common.BusinessException;
import com.hireflow.candidatures.common.RejectedApplicationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ApplicationController.class)
class ApplicationControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean ApplicationService service;

    @Test
    void depotAsynchrone() throws Exception {
        var result = com.hireflow.candidatures.application.dto.ApplicationResponse.from(
                com.hireflow.candidatures.application.entite.Application.builder()
                        .id(12L).statut(ApplicationStatus.EN_ATTENTE_CANDIDAT).build());
        when(service.deposer(any(), any())).thenReturn(result);
        mvc.perform(post("/applications").header("idempotencyKey", "demo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"offerId\":3,\"candidatEmail\":\"amine@email.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Location", "/applications/12"))
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE_CANDIDAT"));
    }

    @Test
    void emailInvalide_renvoie400() throws Exception {
        mvc.perform(post("/applications").header("idempotencyKey","invalid").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"offerId\":1,\"candidatEmail\":\"pas-un-email\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void transitionInterdite_renvoie409() throws Exception {
        when(service.decider(12L, ApplicationStatus.RETENUE)).thenThrow(new BusinessException("Transition interdite"));

        mvc.perform(patch("/applications/12/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"statut\":\"RETENUE\"}"))
                .andExpect(status().isConflict());
    }
}
