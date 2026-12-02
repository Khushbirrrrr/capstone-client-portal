package com.capstone.clientportal.service;

import com.capstone.clientportal.entity.*;
import com.capstone.clientportal.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;

@Service
public class AllocationReleaseService {
    private final TermRepository terms;
    private final GroupRepository groups;
    private final ProjectRepository projects;
    private final FinalAllocationRepository finals;
    private final PublishedAllocationRepository published;
    private final UserRepository users;

    public AllocationReleaseService(TermRepository terms, GroupRepository groups,
            ProjectRepository projects, FinalAllocationRepository finals,
            PublishedAllocationRepository published, UserRepository users) {
        this.terms = terms; this.groups = groups; this.projects = projects;
        this.finals = finals; this.published = published; this.users = users;
    }

    public record Summary(int students, int groups, int approvedProjects, int confirmedGroups,
            int unconfirmedGroups, boolean published) {}
    public record StudentAllocation(String status, String term, String groupName,
            String projectTitle, List<String> members, Instant publishedAt) {}

    @Transactional(readOnly = true)
    public Summary summary(Long termId) {
        var term = requireTerm(termId);
        var groupRows = groups.findByTermId(termId);
        var confirmedIds = new HashSet<Long>();
        finals.findByTermIdOrderByGroupId(termId).forEach(row -> confirmedIds.add(row.getGroupId()));
        int confirmed = (int) groupRows.stream().filter(g -> confirmedIds.contains(g.getId())).count();
        int students = (int) groupRows.stream().flatMap(g -> g.getMembers().stream())
                .map(AppUser::getUsername).distinct().count();
        return new Summary(students, groupRows.size(),
                Math.toIntExact(projects.countByStatusAndTerm("APPROVED", term.getName())),
                confirmed, groupRows.size() - confirmed, published.existsByTermId(termId));
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public Summary publish(Long termId, String faculty) {
        var term = requireTerm(termId);
        if (published.existsByTermId(termId)) throw conflict("Term already published");
        var groupRows = groups.findByTermId(termId);
        var finalRows = finals.findByTermIdOrderByGroupId(termId);
        if (finalRows.isEmpty() || finalRows.size() != groupRows.size())
            throw conflict("Confirm all current groups before publication");
        var byGroup = new HashMap<Long, FinalAllocation>();
        finalRows.forEach(row -> byGroup.put(row.getGroupId(), row));
        var approved = new HashSet<Long>();
        projects.findByStatusAndTerm("APPROVED", term.getName()).forEach(p -> approved.add(p.getId()));
        var seen = new HashSet<String>();
        var snapshots = new ArrayList<PublishedAllocation>();
        Instant now = Instant.now();
        for (var group : groupRows) {
            var row = byGroup.get(group.getId());
            if (row == null || !Objects.equals(row.getGroupName(), group.getName())
                    || !approved.contains(row.getProjectId()) || group.getMembers().isEmpty())
                throw conflict("Groups or projects changed after confirmation");
            var names = new ArrayList<String>();
            for (var member : group.getMembers()) {
                if (!member.isActive() || !"STUDENT".equals(member.getRole())
                        || member.getUsername() == null || !seen.add(member.getUsername()))
                    throw conflict("Every student must be active and belong to only one group in this term");
                names.add(member.getUsername());
            }
            names.sort(String::compareTo);
            for (String username : names)
                snapshots.add(new PublishedAllocation(termId, username, group.getName(),
                        row.getProjectTitle(), String.join(",", names), faculty, now));
        }
        published.saveAllAndFlush(snapshots);
        return summary(termId);
    }

    @Transactional(readOnly = true)
    public StudentAllocation studentAllocation(String username) {
        var user = users.findByUsername(username).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Student account unavailable"));
        if (!user.isActive() || !"STUDENT".equals(user.getRole()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Student account unavailable");
        var term = terms.findByActiveTrue().orElse(null);
        if (term == null) return new StudentAllocation("PENDING", null, null, null, List.of(), null);
        return published.findByTermIdAndStudentUsername(term.getId(), username)
                .map(row -> new StudentAllocation("PUBLISHED", term.getName(), row.getGroupName(),
                        row.getProjectTitle(), List.of(row.getMemberNames().split(",")), row.getPublishedAt()))
                .orElseGet(() -> new StudentAllocation("PENDING", term.getName(), null, null, List.of(), null));
    }

    @Transactional(readOnly = true)
    public String csv(Long termId) {
        var term = requireTerm(termId);
        String status = published.existsByTermId(termId) ? "PUBLISHED" : "CONFIRMED";
        var csv = new StringBuilder("Term,Group,Project,Status\r\n");
        for (var row : finals.findByTermIdOrderByGroupId(termId)) {
            csv.append(cell(term.getName())).append(',').append(cell(row.getGroupName())).append(',')
                .append(cell(row.getProjectTitle())).append(',').append(cell(status)).append("\r\n");
        }
        return csv.toString();
    }

    // Quote every cell and neutralize spreadsheet formulas, including leading whitespace.
    static String cell(String value) {
        String safe = value == null ? "" : value;
        String stripped = safe.stripLeading();
        if (!stripped.isEmpty() && "=+-@".indexOf(stripped.charAt(0)) >= 0
                || !safe.isEmpty() && "\t\r\n".indexOf(safe.charAt(0)) >= 0)
            safe = "'" + safe;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private Term requireTerm(Long id) {
        return terms.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Term not found"));
    }
    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
