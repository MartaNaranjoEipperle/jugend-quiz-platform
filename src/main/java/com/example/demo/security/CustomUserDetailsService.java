package com.example.demo.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.example.demo.model.Player;
import com.example.demo.repository.PlayerRepository;

@Service
/**
 * Lädt Benutzer für Spring Security anhand von E-Mail-Adresse <b>oder</b> Benutzername.
 */
public class CustomUserDetailsService implements UserDetailsService {
    private final PlayerRepository playerRepository;

    public CustomUserDetailsService(PlayerRepository playerRepository) {
        this.playerRepository = playerRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        String clean = login != null ? login.trim() : "";
        Player player = playerRepository.findByEmail(clean)
            .or(() -> playerRepository.findByUsernameIgnoreCase(clean))
            .orElseThrow(() -> new UsernameNotFoundException("Nicht gefunden: " + clean));
        return new CustomUserDetails(player);
    }
}  