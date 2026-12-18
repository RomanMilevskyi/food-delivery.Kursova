package com.example.delivery.repository;

import com.example.delivery.model.RewardDish;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RewardDishRepository extends JpaRepository<RewardDish, Long> {
    List<RewardDish> findAllByOrderByIdAsc();
}