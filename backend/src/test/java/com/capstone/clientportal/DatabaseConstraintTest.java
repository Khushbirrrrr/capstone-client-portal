package com.capstone.clientportal;

import com.capstone.clientportal.entity.*;
import com.capstone.clientportal.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class DatabaseConstraintTest {
    @Autowired UserRepository users;
    @Autowired TermRepository terms;
    @Autowired GroupRepository groups;
    @Autowired ProjectRepository projects;
    @Autowired PreferenceRepository preferences;
    @Autowired JdbcTemplate jdbc;

    AppUser user(String name, String email) {
        var user = new AppUser();
        user.setUsername(name); user.setEmail(email); user.setRole("STUDENT");
        user.setPasswordHash("test-placeholder-not-a-login");
        return users.saveAndFlush(user);
    }

    @Test void legacyQueryDoesNotLoadModernAccounts() {
        var legacy = user("legacytest", "legacy@example.invalid");
        var modern = user("moderntest", "modern@portal.invalid");
        var found = users.findLegacyAccounts().stream().map(AppUser::getId).toList();
        assertTrue(found.contains(legacy.getId()));
        assertFalse(found.contains(modern.getId()));
    }

    @Test void databaseRejectsDuplicateGroupMembership() {
        var term = terms.saveAndFlush(new Term("Constraint term", false));
        var student = user("membertest", "membertest@portal.invalid");
        var group = new StudentGroup(); group.setName("Group A"); group.setTerm(term);
        group.setMembers(List.of(student));
        group = groups.saveAndFlush(group);
        Long groupId = group.getId();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "insert into student_group_members (group_id, user_id) values (?, ?)", groupId, student.getId()));
    }

    @Test void databaseRejectsDuplicatePreferenceForSameProject() {
        var student = user("preferencetest", "preferencetest@portal.invalid");
        var project = projects.saveAndFlush(new Project("Project A", "Demo", "APPROVED", "Constraint term"));
        preferences.saveAndFlush(new RankedPreference(student, project, "Constraint term", 1, Instant.now()));
        assertThrows(DataIntegrityViolationException.class, () -> preferences.saveAndFlush(
                new RankedPreference(student, project, "Constraint term", 2, Instant.now())));
    }
}
