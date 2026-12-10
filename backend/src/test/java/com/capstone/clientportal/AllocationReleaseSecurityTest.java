package com.capstone.clientportal;

import com.capstone.clientportal.config.SecurityConfig;
import com.capstone.clientportal.controller.AllocationReleaseController;
import com.capstone.clientportal.service.AllocationReleaseService;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AllocationReleaseController.class)
@Import(SecurityConfig.class)
class AllocationReleaseSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean AllocationReleaseService service;

    // Independent synthetic accounts and IDs: no dependency on seeded or real users.
    private String account(String role) {
        return role + "-" + UUID.randomUUID().toString().substring(0, 12);
    }

    private long termId() {
        return ThreadLocalRandom.current().nextLong(1, 1000000);
    }

    @RepeatedTest(3)
    void studentsCannotReadFacultySummaryPublishOrExport() throws Exception {
        String student = account("student");
        long term = termId();
        mvc.perform(get("/api/matching/release/{termId}", term).with(user(student).roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/matching/release/{termId}", term).with(user(student).roles("STUDENT")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/matching/release/{termId}/csv", term).with(user(student).roles("STUDENT")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @RepeatedTest(3)
    void facultyCannotUseStudentEndpoint() throws Exception {
        mvc.perform(get("/api/student/allocation").with(user(account("faculty")).roles("FACULTY")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @RepeatedTest(3)
    void studentEndpointUsesAuthenticatedPrincipal() throws Exception {
        String student = account("student");
        String other = account("other");
        String term = "Test term " + termId();
        when(service.studentAllocation(student)).thenReturn(
                new AllocationReleaseService.StudentAllocation("PENDING", term, null, null, List.of(), null));
        mvc.perform(get("/api/student/allocation").param("username", other).with(user(student).roles("STUDENT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"));
        verify(service).studentAllocation(student);
        verify(service, never()).studentAllocation(other);
    }

    @RepeatedTest(3)
    void publicationRequiresCsrf() throws Exception {
        mvc.perform(post("/api/matching/release/{termId}", termId()).with(user(account("faculty")).roles("FACULTY")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void anonymousRequestsAreRejected() throws Exception {
        mvc.perform(get("/api/student/allocation")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/matching/release/{termId}", termId())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/matching/release/{termId}", termId()).with(csrf()))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }
}
