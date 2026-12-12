package com.example.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.PlayerAvatar;

/** Datenzugriff auf Profilbilder (Schlüssel = Spieler-ID). */
public interface PlayerAvatarRepository extends JpaRepository<PlayerAvatar, Long> {
}
