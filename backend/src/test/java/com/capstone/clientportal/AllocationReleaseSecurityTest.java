package com.capstone.clientportal;

import com.capstone.clientportal.config.SecurityConfig;
import com.capstone.clientportal.controller.AllocationReleaseController;
import com.capstone.clientportal.service.AllocationReleaseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AllocationReleaseController.class)
@Import(SecurityConfig.class)
class AllocationReleaseSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean AllocationReleaseService service;

    @Test void studentsCannotPublishOrExport() throws Exception {
        mvc.perform(post("/api/matching/release/1").with(user("student1").roles("STUDENT")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/matching/release/1/csv").with(user("student1").roles("STUDENT")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test void facultyCannotUseStudentEndpoint() throws Exception {
        mvc.perform(get("/api/student/allocation").with(user("faculty").roles("FACULTY")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test void studentEndpointUsesAuthenticatedPrincipal() throws Exception {
        when(service.studentAllocation("student1")).thenReturn(
                new AllocationReleaseService.StudentAllocation("PENDING", "Fall 2026", null, null, List.of(), null));
        mvc.perform(get("/api/student/allocation?username=student2").with(user("student1").roles("STUDENT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"));
        verify(service).studentAllocation("student1");
    }

    @Test void publicationRequiresCsrf() throws Exception {
        mvc.perform(post("/api/matching/release/1").with(user("faculty").roles("FACULTY")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }
}
