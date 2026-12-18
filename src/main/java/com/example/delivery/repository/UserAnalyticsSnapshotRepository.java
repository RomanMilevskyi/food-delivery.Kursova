package com.example.delivery.repository;

import com.example.delivery.model.UserAnalyticsSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAnalyticsSnapshotRepository extends JpaRepository<UserAnalyticsSnapshot, Long> {
    List<UserAnalyticsSnapshot> findTop10ByUsernameOrderByCreatedAtDesc(String username);

    Optional<UserAnalyticsSnapshot> findFirstByUsernameOrderByIdDesc(String username);
}