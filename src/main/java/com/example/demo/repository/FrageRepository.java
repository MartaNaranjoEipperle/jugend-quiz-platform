package com.example.demo.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.Frage;

/**
 * Datenzugriff auf {@link com.example.demo.model.Frage}.
 */
public interface FrageRepository extends JpaRepository<Frage, Long> {
    List<Frage> findByKategorieId(Long kategorieId);
}