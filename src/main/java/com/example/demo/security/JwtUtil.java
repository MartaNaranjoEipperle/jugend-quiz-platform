package com.example.demo.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

@Component
/**
 * Erzeugt und prüft JSON Web Tokens für den REST-Login. Das Signaturgeheimnis kann über die
 * Umgebungsvariable {@code JWT_SECRET} gesetzt werden (Standardwert nur für lokale Entwicklung).
 */
public class JwtUtil {

    // Ein sicherer geheimer Schlüssel für JWT (mindestens 256 Bit)
    // Aus der Umgebungsvariable JWT_SECRET; der Standardwert dient nur der lokalen Entwicklung.
    private static final String DEFAULT_SECRET = "meinSuperGeheimesQuizGeheimSchluesselDasLangeGenugIst2026!";
    private final SecretKey key = Keys.hmacShaKeyFor(
            System.getenv().getOrDefault("JWT_SECRET", DEFAULT_SECRET).getBytes());

    // Token für einen Spieler generieren (gültig für 24 Stunden)
    public String generateToken(String email) {
        return Jwts.builder()
                .subject(email)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 86400000)) // 24 Std.
                .signWith(key)
                .compact();
    }

    // E-Mail / Benutzername aus dem Token extrahieren
    public String extractEmail(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return claims.getSubject();
    }

    // Prüfen, ob das Token gültig ist
    public boolean validateToken(String token, String email) {
        final String extractedEmail = extractEmail(token);
        return (extractedEmail.equals(email) && !isTokenExpired(token));
    }

    private boolean isTokenExpired(String token) {
        Date expiration = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getExpiration();
        return expiration.before(new Date());
    }
}