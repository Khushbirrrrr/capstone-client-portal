package com.capstone.clientportal.entity;

import jakarta.persistence.*;
import java.time.Instant;

/** Immutable student-facing snapshot, created only when faculty releases a term. */
@Entity
@Table(name = "published_allocations", uniqueConstraints = @UniqueConstraint(
    name = "uq_published_term_student", columnNames = {"term_id", "student_username"}))
public class PublishedAllocation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "term_id", nullable = false)
    private Long termId;
    @Column(name = "student_username", nullable = false, length = 60)
    private String studentUsername;
    @Column(nullable = false)
    private String groupName;
    @Column(nullable = false)
    private String projectTitle;
    @Column(nullable = false, length = 300)
    private String memberNames;
    @Column(nullable = false)
    private String publishedBy;
    @Column(nullable = false)
    private Instant publishedAt;

    protected PublishedAllocation() {}
    public PublishedAllocation(Long termId, String studentUsername, String groupName,
            String projectTitle, String memberNames, String publishedBy, Instant publishedAt) {
        this.termId = termId;
        this.studentUsername = studentUsername;
        this.groupName = groupName;
        this.projectTitle = projectTitle;
        this.memberNames = memberNames;
        this.publishedBy = publishedBy;
        this.publishedAt = publishedAt;
    }
    public String getGroupName() { return groupName; }
    public String getProjectTitle() { return projectTitle; }
    public String getMemberNames() { return memberNames; }
    public Instant getPublishedAt() { return publishedAt; }
}
