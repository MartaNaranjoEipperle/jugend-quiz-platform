package com.example.demo.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import com.example.demo.model.Player;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.service.ProfileService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * REST-Endpunkte für das eigene Profil. Alle Änderungen wirken ausschließlich auf den
 * <b>angemeldeten</b> Benutzer (aus der Session), nie auf einen vom Client genannten Namen.
 * Öffentlich sind nur das Abrufen von Profilbildern und Namensfarben (für Ranking/Chat).
 */
@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    /** Einfaches Standard-Männchen, wenn kein Profilbild gewählt wurde. */
    private static final String DEFAULT_AVATAR_SVG = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">\
            <rect width="100" height="100" fill="#1e293b"/>\
            <circle cx="50" cy="38" r="18" fill="#94a3b8"/>\
            <path d="M14 100c0-22 16-38 36-38s36 16 36 38z" fill="#94a3b8"/></svg>""";

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    /** Eigene Profildaten (ohne Passwort). */
    @GetMapping("/me")
    public ResponseEntity<?> me(@AuthenticationPrincipal CustomUserDetails user) {
        Player p = profileService.getPlayer(user.getPlayer().getId());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", p.getUsername());
        body.put("email", p.getEmail());
        body.put("nameColor", p.getNameColor());
        body.put("score", p.getScore());
        body.put("hasAvatar", profileService.hasAvatar(p.getId()));
        return ResponseEntity.ok(body);
    }

    /** Namensfarbe ändern ({@code {"color":"#22d3ee"}}; leer = Standard). */
    @PutMapping("/color")
    public ResponseEntity<?> color(@AuthenticationPrincipal CustomUserDetails user,
                                   @RequestBody Map<String, String> body) {
        Player p = profileService.updateColor(user.getPlayer().getId(), body.get("color"));
        return ResponseEntity.ok(Map.of("nameColor", p.getNameColor() == null ? "" : p.getNameColor()));
    }

    /** Passwort ändern ({@code currentPassword}, {@code newPassword}). */
    @PutMapping("/password")
    public ResponseEntity<?> password(@AuthenticationPrincipal CustomUserDetails user,
                                      @RequestBody Map<String, String> body) {
        profileService.changePassword(user.getPlayer().getId(), body.get("currentPassword"), body.get("newPassword"));
        return ResponseEntity.ok(Map.of("status", "PASSWORD_CHANGED"));
    }

    /** Profilbild hochladen (PNG/JPG/WebP, max. 1 MB). */
    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadAvatar(@AuthenticationPrincipal CustomUserDetails user,
                                          @RequestParam("file") MultipartFile file) throws IOException {
        profileService.saveAvatar(user.getPlayer().getId(), file.getBytes());
        return ResponseEntity.ok(Map.of("status", "AVATAR_SAVED"));
    }

    /** Profilbild entfernen (danach wieder das Standard-Männchen). */
    @DeleteMapping("/avatar")
    public ResponseEntity<?> deleteAvatar(@AuthenticationPrincipal CustomUserDetails user) {
        profileService.removeAvatar(user.getPlayer().getId());
        return ResponseEntity.ok(Map.of("status", "AVATAR_REMOVED"));
    }

    /** Öffentlich: Profilbild eines Spielers oder das Standard-Männchen. */
    @GetMapping("/avatar/{username}")
    public ResponseEntity<byte[]> avatar(@PathVariable("username") String username) {
        return profileService.findAvatarByUsername(username)
                .map(a -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(a.getContentType()))
                        .cacheControl(CacheControl.noCache())
                        .body(a.getData()))
                .orElseGet(() -> ResponseEntity.ok()
                        .contentType(MediaType.valueOf("image/svg+xml"))
                        .cacheControl(CacheControl.noCache())
                        .body(DEFAULT_AVATAR_SVG.getBytes(StandardCharsets.UTF_8)));
    }

    /** Öffentlich: Benutzername → Namensfarbe (nur Spieler mit gewählter Farbe). */
    @GetMapping("/styles")
    public ResponseEntity<Map<String, String>> styles() {
        return ResponseEntity.ok(profileService.getNameColors());
    }

    /**
     * Konto endgültig löschen ({@code {"password":"..."}}). Danach wird die Session beendet.
     */
    @DeleteMapping
    public ResponseEntity<?> deleteAccount(@AuthenticationPrincipal CustomUserDetails user,
                                           @RequestBody Map<String, String> body,
                                           HttpServletRequest request) {
        profileService.deleteAccount(user.getPlayer().getId(), body.get("password"));
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.ok(Map.of("status", "DELETED"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<String> tooLarge() {
        return ResponseEntity.badRequest().body("Das Bild ist zu groß (maximal 1 MB).");
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<String> badRequest(RuntimeException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }
}
