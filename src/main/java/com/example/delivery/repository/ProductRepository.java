package com.example.delivery.repository;

import com.example.delivery.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    // Метод для фільтрації товарів за категорією
    List<Product> findByCategoryId(Long categoryId);
}