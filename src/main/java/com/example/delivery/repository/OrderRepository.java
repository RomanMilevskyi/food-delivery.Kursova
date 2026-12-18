package com.example.delivery.repository;

import com.example.delivery.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByUsernameOrderByCreatedAtDesc(String username);
    List<Order> findByUsernameOrderByIdDesc(String username);
    List<Order> findAllByOrderByIdDesc();
    List<Order> findByStatusOrderByIdDesc(String status);
}