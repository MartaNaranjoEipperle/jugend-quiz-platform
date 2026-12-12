package com.example.demo.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.example.demo.model.Player;
import com.example.demo.repository.PlayerRepository;

@Service
/**
 * Lädt Benutzer für Spring Security anhand der E-Mail-Adresse.
 */
public class CustomUserDetailsService implements UserDetailsService {
    private final PlayerRepository playerRepository;

    public CustomUserDetailsService(PlayerRepository playerRepository) {
        this.playerRepository = playerRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Player player = playerRepository.findByEmail(email)
            .orElseThrow(() -> new UsernameNotFoundException("Nicht gefunden: " + email));
        return new CustomUserDetails(player);
    }
}  