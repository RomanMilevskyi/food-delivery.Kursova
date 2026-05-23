package com.example.delivery.repository;

import com.example.delivery.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OrderRepository extends JpaRepository<Order, Integer> {
    List<Order> findByUsernameOrderByCreatedAtDesc(String username);
}