package com.hireflow.candidatures.lecture;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AutonomieTest {
    @Test
    void seulLeRepositoryDeLectureEstInjecte() {
        assertArrayEquals(new Class<?>[]{CandidatureVueRepository.class},
                DetailController.class.getDeclaredConstructors()[0].getParameterTypes());
    }
}
