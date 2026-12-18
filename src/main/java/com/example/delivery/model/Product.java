package com.example.delivery.model;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "products")
@Data
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private Double price;
    private String description;

    @Column(name = "dish_type")
    private String dishType;

    @ManyToOne
    @JoinColumn(name = "category_id")
    private Category category;
}