package com.example.demo;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Prüft, dass der Spring-Kontext startet. Läuft mit dem Profil "h2" (In-Memory-Datenbank),
 * damit für die Tests keine MySQL-Verbindung nötig ist.
 */
@SpringBootTest
@ActiveProfiles("h2")
class DemoApplicationTests {

	@Test
	void contextLoads() {
	}

}
