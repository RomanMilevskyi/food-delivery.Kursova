package com.example.delivery.model;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_analytics_snapshots")
@Data
public class UserAnalyticsSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", length = 100, nullable = false)
    private String username;

    @Column(name = "orders_analyzed", nullable = false)
    private Integer ordersAnalyzed;

    @Column(name = "top_dishes_summary", columnDefinition = "TEXT", nullable = false)
    private String topDishesSummary;

    @Column(name = "top_cuisines_summary", columnDefinition = "TEXT", nullable = false)
    private String topCuisinesSummary;

    @Column(name = "total_spent", nullable = false)
    private Double totalSpent = 0.0;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.totalSpent == null) {
            this.totalSpent = 0.0;
        }
    }
}