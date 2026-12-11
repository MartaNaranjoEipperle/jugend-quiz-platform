package com.example.demo.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.demo.security.CustomUserDetails;
import com.example.demo.service.GameService;

/**
 * Liefert die Thymeleaf-Seiten (HTML) für den Browser. Die Formular-Registrierung
 * ({@code /process_signup}) ruft dieselbe Service-Methode auf wie der REST-Endpunkt
 * {@code POST /api/users/register} (UserController), antwortet aber mit einer Seite
 * bzw. einem Redirect statt mit JSON.
 */
@Controller
public class ViewController {

    private static final Logger log = LoggerFactory.getLogger(ViewController.class);

    private final GameService gameService;

    public ViewController(GameService gameService) {
        this.gameService = gameService;
    }

    /** Startseite (Lobby-Ansicht). */
    @GetMapping("/")
    public String showHomepage(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        if (userDetails != null) {
            model.addAttribute("currentPlayer", userDetails.getPlayer());
        }
        return "index";
    }

    @GetMapping("/login")
    public String showLoginForm() {
        return "login";
    }

    @GetMapping("/signup")
    public String showSignupForm() {
        return "signup_form";
    }

    @PostMapping("/process_signup")
    public String processSignup(@RequestParam String username,
                                @RequestParam String email,
                                @RequestParam String password) {
        try {
            gameService.registerPlayer(username, email, password);
            return "signup_success";
        } catch (Exception e) {
            log.warn("Registrierung fehlgeschlagen für E-Mail '{}' / Benutzer '{}': {}", email, username, e.getMessage(), e);
            return "redirect:/signup?error=true";
        }
    }
}
