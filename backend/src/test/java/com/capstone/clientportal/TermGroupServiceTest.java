package com.capstone.clientportal;

import com.capstone.clientportal.entity.AppUser;
import com.capstone.clientportal.entity.Term;
import com.capstone.clientportal.repository.GroupRepository;
import com.capstone.clientportal.repository.FinalAllocationRepository;
import com.capstone.clientportal.repository.TermRepository;
import com.capstone.clientportal.repository.UserRepository;
import com.capstone.clientportal.service.TermGroupService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.Locale;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TermGroupServiceTest {
    @Mock TermRepository terms;
    @Mock GroupRepository groups;
    @Mock FinalAllocationRepository allocations;
    @Mock UserRepository users;
    @InjectMocks TermGroupService service;

    private String studentName() {
        return "student-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test void activatesOnlyRequestedTermAndDeactivatesCurrentTerms() {
        Term previous = new Term("Previous term", true);
        Term chosen = new Term("New term", false);
        ReflectionTestUtils.setField(previous, "id", 11L);
        ReflectionTestUtils.setField(chosen, "id", 12L);
        when(terms.findById(12L)).thenReturn(Optional.of(chosen));
        when(terms.findAllByActiveTrue()).thenReturn(List.of(previous));
        assertSame(chosen, service.activate(12L));
        assertFalse(previous.isActive());
        assertTrue(chosen.isActive());
        verify(terms, never()).findAll();
        verify(terms).flush();
    }

    @Test void rejectsMoreThanFourMembersBeforeLookingUpUsers() {
        // Generate the values instead of relying on several specific test accounts.
        List<String> names = IntStream.rangeClosed(1, 5).mapToObj(i -> studentName()).toList();
        when(terms.findById(1L)).thenReturn(Optional.of(new Term("Fall 2026", true)));
        assertThrows(ResponseStatusException.class,
                () -> service.createGroup("Group A", 1L, names));
        verifyNoInteractions(users);
        verify(groups, never()).save(any());
    }

    @Test void rejectsDuplicateUsernamesIgnoringCase() {
        when(terms.findById(1L)).thenReturn(Optional.of(new Term("Fall 2026", true)));
        AppUser first = new AppUser();
        String username = studentName();
        first.setUsername(username); first.setRole("STUDENT"); first.setActive(true);
        when(users.findByUsername(username)).thenReturn(Optional.of(first));
        assertThrows(ResponseStatusException.class,
                () -> service.createGroup("Group A", 1L, List.of(username.toUpperCase(Locale.ROOT), username)));
        verify(groups, never()).save(any());
    }

    @Test void rejectsBlankMemberUsername() {
        when(terms.findById(1L)).thenReturn(Optional.of(new Term("Fall 2026", true)));
        assertThrows(ResponseStatusException.class,
                () -> service.createGroup("Group A", 1L, List.of("  ")));
        verifyNoInteractions(users);
        verify(groups, never()).save(any());
    }

    @Test void rejectsEmptyMemberList() {
        when(terms.findById(1L)).thenReturn(Optional.of(new Term("Fall 2026", true)));
        assertThrows(ResponseStatusException.class,
                () -> service.createGroup("Group A", 1L, List.of()));
        verifyNoInteractions(users);
        verify(groups, never()).save(any());
    }
    @Test void rejectsStudentAlreadyInAnotherGroupInSameTerm() {
        when(terms.findById(1L)).thenReturn(Optional.of(new Term("Fall 2026", true)));
        AppUser member = new AppUser();
        String username = studentName();
        member.setId(12L); member.setUsername(username); member.setRole("STUDENT");
        when(users.findByUsername(username)).thenReturn(Optional.of(member));
        when(groups.existsByTermIdAndMembers_Id(1L, 12L)).thenReturn(true);
        assertThrows(ResponseStatusException.class,
                () -> service.createGroup("Group B", 1L, List.of(username)));
        verify(groups, never()).save(any());
    }
    @Test void rejectsGroupCreationAfterConfirmation() {
        when(terms.findById(1L)).thenReturn(Optional.of(new Term("Fall 2026", true)));
        when(allocations.existsByTermId(1L)).thenReturn(true);
        assertThrows(ResponseStatusException.class,
                () -> service.createGroup("Group B", 1L, List.of(studentName())));
        verify(groups, never()).save(any());
    }
}
