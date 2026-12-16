package fr.isen.appmanagement.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/test")
public class RoleTestController {

    @GetMapping("/owner")
    public Map<String, Object> owner(
            Authentication authentication) {

        return Map.of(
            "message", "Acces OWNER autorise",
            "uid", authentication.getName(),
            "roles", authentication.getAuthorities()
        );
    }

    @GetMapping("/collector")
    public Map<String, Object> collector(
            Authentication authentication) {

        return Map.of(
            "message", "Acces COLLECTOR autorise",
            "uid", authentication.getName(),
            "roles", authentication.getAuthorities()
        );
    }

    @GetMapping("/common")
    public Map<String, Object> common(
            Authentication authentication) {

        return Map.of(
            "message", "Utilisateur authentifie",
            "uid", authentication.getName(),
            "roles", authentication.getAuthorities()
        );
    }
}