package com.example.delivery.model;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "reward_dishes")
@Data
public class RewardDish {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(name = "cuisine_name", nullable = false)
    private String cuisineName;

    private String description;

    @Column(name = "points_cost", nullable = false)
    private int pointsCost;
}