package com.example.demo.service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.model.Lobby;
import com.example.demo.model.Player;
import com.example.demo.model.PlayerAvatar;
import com.example.demo.repository.PlayerAvatarRepository;
import com.example.demo.repository.PlayerRepository;
import com.example.demo.repository.SpielErgebnisRepository;

/**
 * Logik rund um das eigene Profil: Namensfarbe, Passwort ändern, Profilbild und Konto löschen.
 * Der Benutzername ist bewusst nicht änderbar, da er im Spiel als Schlüssel dient.
 */
@Service
public class ProfileService {

    /** Maximale Größe eines Profilbilds (1 MB). */
    public static final long MAX_AVATAR_BYTES = 1_048_576L;
    public static final int MIN_PASSWORD_LENGTH = 8;
    private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");

    private final PlayerRepository playerRepository;
    private final PlayerAvatarRepository avatarRepository;
    private final PasswordEncoder passwordEncoder;
    private final GameService gameService;
    private final SpielErgebnisRepository ergebnisRepository;

    public ProfileService(PlayerRepository playerRepository,
                          PlayerAvatarRepository avatarRepository,
                          PasswordEncoder passwordEncoder,
                          GameService gameService,
                          SpielErgebnisRepository ergebnisRepository) {
        this.playerRepository = playerRepository;
        this.avatarRepository = avatarRepository;
        this.passwordEncoder = passwordEncoder;
        this.gameService = gameService;
        this.ergebnisRepository = ergebnisRepository;
    }

    private Player require(Long playerId) {
        return playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Spieler nicht gefunden."));
    }

    @Transactional(readOnly = true)
    public Player getPlayer(Long playerId) {
        return require(playerId);
    }

    @Transactional(readOnly = true)
    public boolean hasAvatar(Long playerId) {
        return avatarRepository.existsById(playerId);
    }

    /** Setzt die Namensfarbe (Hex, z. B. "#22d3ee"); leer/null setzt die Standardfarbe. */
    @Transactional
    public Player updateColor(Long playerId, String color) {
        Player player = require(playerId);
        if (color == null || color.isBlank()) {
            player.setNameColor(null);
        } else if (HEX_COLOR.matcher(color.trim()).matches()) {
            player.setNameColor(color.trim().toLowerCase());
        } else {
            throw new RuntimeException("Ungültige Farbe.");
        }
        return playerRepository.save(player);
    }

    /** Ändert das Passwort; das aktuelle Passwort muss korrekt angegeben werden. */
    @Transactional
    public void changePassword(Long playerId, String currentPassword, String newPassword) {
        Player player = require(playerId);
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, player.getPassword())) {
            throw new RuntimeException("Das aktuelle Passwort ist falsch.");
        }
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new RuntimeException("Das neue Passwort muss mindestens " + MIN_PASSWORD_LENGTH + " Zeichen lang sein.");
        }
        player.setPassword(passwordEncoder.encode(newPassword));
        playerRepository.save(player);
    }

    /** Speichert ein Profilbild (PNG, JPEG oder WebP, max. 1 MB). Der Typ wird an den Dateibytes erkannt. */
    @Transactional
    public void saveAvatar(Long playerId, byte[] data) {
        require(playerId);
        if (data == null || data.length == 0) {
            throw new RuntimeException("Keine Datei ausgewählt.");
        }
        if (data.length > MAX_AVATAR_BYTES) {
            throw new RuntimeException("Das Bild ist zu groß (maximal 1 MB).");
        }
        String type = detectImageType(data);
        if (type == null) {
            throw new RuntimeException("Nur PNG-, JPG- oder WebP-Bilder sind erlaubt.");
        }
        avatarRepository.save(new PlayerAvatar(playerId, type, data));
    }

    @Transactional
    public void removeAvatar(Long playerId) {
        if (avatarRepository.existsById(playerId)) {
            avatarRepository.deleteById(playerId);
        }
    }

    /** Profilbild zu einem Benutzernamen, falls vorhanden. */
    @Transactional(readOnly = true)
    public Optional<PlayerAvatar> findAvatarByUsername(String username) {
        return playerRepository.findByUsername(username)
                .flatMap(p -> avatarRepository.findById(p.getId()));
    }

    /** Benutzername → Namensfarbe für alle Spieler, die eine Farbe gewählt haben. */
    @Transactional(readOnly = true)
    public Map<String, String> getNameColors() {
        Map<String, String> colors = new HashMap<>();
        playerRepository.findByNameColorIsNotNull()
                .forEach(p -> colors.put(p.getUsername(), p.getNameColor()));
        return colors;
    }

    /**
     * Löscht das Konto endgültig aus der Datenbank (Spieler, Profilbild, Lobby-Zugehörigkeit).
     * Erfordert das aktuelle Passwort und ist während einer laufenden Partie nicht möglich.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteAccount(Long playerId, String password) {
        Player player = require(playerId);
        if (password == null || !passwordEncoder.matches(password, player.getPassword())) {
            throw new RuntimeException("Das Passwort ist falsch.");
        }
        Lobby lobby = player.getLobby();
        if (lobby != null && lobby.getStatus() == Lobby.LobbyStatus.IN_GAME) {
            throw new RuntimeException("Während eines laufenden Spiels kann das Konto nicht gelöscht werden.");
        }
        gameService.logoutPlayer(player.getUsername(), null); // aus Lobby entfernen, Aktivität löschen
        removeAvatar(playerId);
        ergebnisRepository.deleteByPlayerId(playerId); // Spielhistorie mit löschen
        playerRepository.delete(player);
    }

    /** Erkennt PNG/JPEG/WebP anhand der ersten Bytes; {@code null} bei anderen Formaten. */
    private static String detectImageType(byte[] d) {
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') {
            return "image/png";
        }
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
