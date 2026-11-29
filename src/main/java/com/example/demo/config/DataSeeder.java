package com.example.demo.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.example.demo.repository.FrageRepository;

@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seedQuizData(FrageRepository frageRepository) {
        return args -> {
            if (frageRepository.count() > 0) {
                return;
            }
            frageRepository.saveAll(FragenKatalog.alleFragen());
        };
    }
}