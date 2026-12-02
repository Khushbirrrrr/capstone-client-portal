package com.capstone.clientportal.repository;

import com.capstone.clientportal.entity.PublishedAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PublishedAllocationRepository extends JpaRepository<PublishedAllocation, Long> {
    boolean existsByTermId(Long termId);
    Optional<PublishedAllocation> findByTermIdAndStudentUsername(Long termId, String studentUsername);
}
