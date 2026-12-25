package com.lyh.collegenavigation;

import com.lyh.collegenavigation.controller.SmartController;
import com.lyh.collegenavigation.dto.UserChoice;
import com.lyh.collegenavigation.entity.PredictContent;
import com.lyh.collegenavigation.recommendation.SmartService;
import com.lyh.collegenavigation.security.CurrentUser;
import com.lyh.collegenavigation.service.AssessmentService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SmartAssessmentPreviewTest {
    @Test
    void quickAssessmentRequiresAdminAndNeverSavesProfile() {
        SmartService smart = mock(SmartService.class);
        CurrentUser users = mock(CurrentUser.class);
        AssessmentService assessment = mock(AssessmentService.class);
        SmartController controller = new SmartController(smart, users, assessment);

        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "需要管理员身份")).when(users).admin(null);
        ResponseStatusException denied = assertThrows(ResponseStatusException.class, () -> controller.assessmentPreview(null));
        assertEquals(HttpStatus.FORBIDDEN, denied.getStatus());
        verifyNoInteractions(assessment, smart);

        doReturn("cc").when(users).admin(null);
        when(assessment.evaluate(any(UserChoice.class))).thenReturn(new PredictContent());
        assertNotNull(controller.assessmentPreview(null));
        org.mockito.ArgumentCaptor<UserChoice> choice = org.mockito.ArgumentCaptor.forClass(UserChoice.class);
        verify(assessment).evaluate(choice.capture());
        int[] answers = choice.getValue().getAnswer_choose();
        assertEquals(124, answers.length);
        assertTrue(java.util.Arrays.stream(answers).allMatch(a -> a == 1 || a == 2));
        verifyNoInteractions(smart);
    }
}
