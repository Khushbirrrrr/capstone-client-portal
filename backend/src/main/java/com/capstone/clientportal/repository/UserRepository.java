package com.capstone.clientportal.repository;

import com.capstone.clientportal.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<AppUser, Long> {
    @Query("select u from AppUser u where u.username is null or trim(u.username) = '' or u.email is null or u.email not like '%@portal.invalid'")
    List<AppUser> findLegacyAccounts();
    Optional<AppUser> findByUsername(String username);
}
