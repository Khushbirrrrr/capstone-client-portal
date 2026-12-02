package com.capstone.clientportal;

import com.capstone.clientportal.entity.*;
import com.capstone.clientportal.repository.*;
import com.capstone.clientportal.service.AllocationReleaseService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AllocationReleaseServiceTest {
    final TermRepository terms = mock(TermRepository.class);
    final GroupRepository groups = mock(GroupRepository.class);
    final ProjectRepository projects = mock(ProjectRepository.class);
    final FinalAllocationRepository finals = mock(FinalAllocationRepository.class);
    final PublishedAllocationRepository published = mock(PublishedAllocationRepository.class);
    final UserRepository users = mock(UserRepository.class);
    final AllocationReleaseService service = new AllocationReleaseService(terms, groups, projects, finals, published, users);

    Term term() {
        var term = new Term("Fall 2026", true);
        ReflectionTestUtils.setField(term, "id", 1L);
        return term;
    }
    AppUser student(String name) {
        var user = new AppUser(); user.setUsername(name); user.setRole("STUDENT"); user.setActive(true);
        return user;
    }

    @Test void studentCannotSeeUnpublishedOrOtherStudentAllocation() {
        when(terms.findByActiveTrue()).thenReturn(Optional.of(term()));
        when(users.findByUsername("student1")).thenReturn(Optional.of(student("student1")));
        var result = service.studentAllocation("student1");
        assertEquals("PENDING", result.status());
        assertNull(result.projectTitle());
        verify(published).findByTermIdAndStudentUsername(1L, "student1");
        verifyNoInteractions(finals);
    }

    @Test void studentSeesOwnPublishedSnapshot() {
        when(terms.findByActiveTrue()).thenReturn(Optional.of(term()));
        when(users.findByUsername("student1")).thenReturn(Optional.of(student("student1")));
        when(published.findByTermIdAndStudentUsername(1L, "student1")).thenReturn(Optional.of(
                new PublishedAllocation(1L, "student1", "Group A", "Project A", "student1,student2", "faculty", Instant.now())));
        var result = service.studentAllocation("student1");
        assertEquals("PUBLISHED", result.status());
        assertEquals("Project A", result.projectTitle());
        assertEquals(List.of("student1", "student2"), result.members());
    }

    @Test void cannotPublishBeforeConfirmation() {
        when(terms.findById(1L)).thenReturn(Optional.of(term()));
        assertThrows(ResponseStatusException.class, () -> service.publish(1L, "faculty"));
        verify(published, never()).saveAllAndFlush(anyList());
    }

    @Test void publicationCreatesStudentSnapshots() {
        var term = term();
        when(terms.findById(1L)).thenReturn(Optional.of(term));
        var group = new StudentGroup(); ReflectionTestUtils.setField(group, "id", 10L);
        group.setName("Group A"); group.setTerm(term); group.setMembers(List.of(student("student1"), student("student2")));
        when(groups.findByTermId(1L)).thenReturn(List.of(group));
        var project = new Project("Project A", "Demo", "APPROVED", term.getName());
        ReflectionTestUtils.setField(project, "id", 20L);
        when(projects.findByStatusAndTerm("APPROVED", term.getName())).thenReturn(List.of(project));
        when(finals.findByTermIdOrderByGroupId(1L)).thenReturn(List.of(
                new FinalAllocation(1L, 10L, 20L, 20L, "Group A", "Project A", null, "faculty")));
        when(published.saveAllAndFlush(anyList())).thenAnswer(call -> {
            when(published.existsByTermId(1L)).thenReturn(true);
            return call.getArgument(0);
        });
        var result = service.publish(1L, "faculty");
        assertTrue(result.published());
        assertEquals(2, result.students());
        assertEquals(1, result.confirmedGroups());
        verify(published).saveAllAndFlush(argThat(rows -> java.util.stream.StreamSupport.stream(rows.spliterator(), false).count() == 2));
    }

    @Test void csvEscapesFormulaAndQuotes() {
        when(terms.findById(1L)).thenReturn(Optional.of(term()));
        when(finals.findByTermIdOrderByGroupId(1L)).thenReturn(List.of(
                new FinalAllocation(1L, 10L, 20L, null, "=1+1", "A, \"B\"", "reason", "faculty")));
        var csv = service.csv(1L);
        assertTrue(csv.contains("\"'=1+1\""));
        assertTrue(csv.contains("\"A, \"\"B\"\"\""));
        assertFalse(csv.contains("reason"));
    }
}
