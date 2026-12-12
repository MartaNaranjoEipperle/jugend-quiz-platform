package com.example.demo.security;

import com.example.demo.model.Player;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.Collection;
import java.util.Collections;

/**
 * Adapter, der einen {@link com.example.demo.model.Player} für Spring Security verfügbar macht
 * (Login erfolgt über die E-Mail-Adresse).
 */
public class CustomUserDetails implements UserDetails {
    private final Player player;

    public CustomUserDetails(Player player) {
        this.player = player;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.emptyList();
    }

    @Override
    public String getPassword() {
        return player.getPassword();
    }

    @Override
    public String getUsername() {
        return player.getEmail();
    }

    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }

    public Player getPlayer() { return player; }
}