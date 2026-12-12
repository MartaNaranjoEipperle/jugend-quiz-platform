package com.example.demo.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
/**
 * Spring-Security-Konfiguration: Formular-Login (Session), BCrypt-Passwort-Hashing,
 * öffentliche Endpunkte und CSRF-Ausnahmen für die REST-Schnittstellen.
 */
public class WebSecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // CSRF-Schutz bleibt aktiv; ausgenommen sind nur Registrierung und Login der REST-Schnittstelle (JWT)
            .csrf(csrf -> csrf.ignoringRequestMatchers("/api/users/register", "/api/users/login"))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/",
                    "/signup",
                    "/process_signup",
                    "/css/**",
                    "/js/**",
                    "/*.jpg",
                    "/api/game/**",
                    "/api/lobbies/**",
                    "/api/users/**",
                    "/api/profile/avatar/**",
                    "/api/profile/styles",
                    "/ws/**",
                    "/websocket/**"
                ).permitAll()
                .anyRequest().authenticated()
            )
            .formLogin(login -> login
                .loginPage("/login")
                .usernameParameter("email")
                .defaultSuccessUrl("/", true)
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .permitAll()
            );

        return http.build();
    }
}
