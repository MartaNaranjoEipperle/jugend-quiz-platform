package com.example.demo.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

/**
 * Das PlayerDto geht an den Client. Es darf keine vertraulichen Daten (Passwort, E-Mail)
 * enthalten – dafür gibt es das DTO überhaupt (statt die Entität Player zurückzugeben).
 */
class PlayerDtoTest {

    @Test
    void dtoEnthaeltKeinPasswort() {
        for (Field f : PlayerDto.class.getDeclaredFields()) {
            assertFalse(f.getName().toLowerCase().contains("password"), "Feld " + f.getName());
            assertFalse(f.getName().toLowerCase().contains("passwort"), "Feld " + f.getName());
        }
        for (Method m : PlayerDto.class.getMethods()) {
            assertFalse(m.getName().toLowerCase().contains("password"), "Methode " + m.getName());
        }
    }

    @Test
    void dtoEnthaeltNurDieFuerDenClientNoetigenFelder() {
        var felder = Arrays.stream(PlayerDto.class.getDeclaredFields()).map(Field::getName).toList();
        assertTrue(felder.containsAll(java.util.List.of("id", "username", "score", "nameColor")));
        assertFalse(felder.contains("email"), "die E-Mail-Adresse gehört nicht in das öffentliche DTO");
    }
}
