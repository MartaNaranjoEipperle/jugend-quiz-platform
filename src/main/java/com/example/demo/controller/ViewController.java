package com.example.demo.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.demo.security.CustomUserDetails;
import com.example.demo.service.GameService;

/**
 * View-Controller zur Steuerung der Thymeleaf-basierten Benutzeroberfläche (HTML-Seiten).
 * Verwaltet die Routen für Startseite, Login-Formular und Registrierungsprozesse.
 */
@Controller
public class ViewController {

    private final GameService gameService;

    public ViewController(GameService gameService) {
        this.gameService = gameService;
    }

    /**
     * Liefert die Startseite der Anwendung aus.
     * 
     * @return Name des Thymeleaf-Templates ("index").
     */
    @GetMapping("/")
    public String showHomepage(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        if (userDetails != null) {
            model.addAttribute("currentPlayer", userDetails.getPlayer());
        }
        return "index";
    }

    /**
     * Zeigt das Anmeldeformular für bestehende Benutzer an.
     * 
     * @return Name des Thymeleaf-Templates ("login").
     */
    @GetMapping("/login")
    public String showLoginForm() {
        return "login"; // Lädt templates/login.html
    }

    /**
     * Zeigt das Registrierungsformular für neue Spieler an.
     * 
     * @return Name des Thymeleaf-Templates ("signup_form").
     */
    @GetMapping("/signup")
    public String showSignupForm() {
        return "signup_form"; // Lädt templates/signup_form.html
    }

    /**
     * Verarbeitet die übermittelten Formulardaten aus der Registrierung (signup_form.html).
     * 
     * @param username Der eingegebene Benutzername.
     * @param email    Die eingegebene E-Mail-Adresse.
     * @param password Das eingegebene Passwort im Klartext.
     * @return Weiterleitung zum Erfolgstemplate bei Erfolg oder zurück zur Registrierung bei Fehlern.
     */
    @PostMapping("/process_signup")
    public String processSignup(@RequestParam String username, @RequestParam String email, @RequestParam String password) {
        try {
            gameService.registerPlayer(username, email, password);
            return "signup_success"; // Lädt templates/signup_success.html bei Erfolg
        } catch (Exception e) {
            return "redirect:/signup?error=true";
        }
    }
}