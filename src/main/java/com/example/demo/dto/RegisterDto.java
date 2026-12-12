package com.example.demo.dto;

/**
 * Eingabedaten für die Registrierung per REST ({@code POST /api/users/register}).
 */
public class RegisterDto {
    private String username;
    private String email;
    private String password;

    // Getter und Setter
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}