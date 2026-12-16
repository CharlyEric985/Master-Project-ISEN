package fr.isen.appmanagement.controller;

import fr.isen.appmanagement.dto.RegisterRequest;
import fr.isen.appmanagement.dto.LoginRequest;
import fr.isen.appmanagement.dto.AuthResponse;
import fr.isen.appmanagement.model.User;
import fr.isen.appmanagement.model.UserStatus;
import fr.isen.appmanagement.service.AuthService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * Inscription publique.
     * Seuls les rôles OWNER et COLLECTOR sont autorisés.
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Valid @RequestBody RegisterRequest request) {

        User user = authService.register(request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                        "message", "Inscription reussie",
                        "uid", user.getUid(),
                        "email", user.getEmail(),
                        "role", user.getRole()
                ));
    }

    /**
     * Connexion accessible aux trois rôles :
     * OWNER, COLLECTOR et SUPER_ADMIN.
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request) {

        return ResponseEntity.ok(
                authService.login(request)
        );
    }

    /**
     * Désactive un compte à partir de son UID.
     * Accessible uniquement au SUPER_ADMIN.
     */
    @PatchMapping("/deactivate/{uid}")
    public ResponseEntity<Void> deactivate(
            @PathVariable String uid) {

        authService.changeAccountStatus(
                uid,
                UserStatus.DEACTIVATED
        );

        return ResponseEntity.noContent().build();
    }

    /**
     * Réactive un compte à partir de son UID.
     * Accessible uniquement au SUPER_ADMIN.
     */
    @PatchMapping("/activate/{uid}")
    public ResponseEntity<Void> activate(
            @PathVariable String uid) {

        authService.changeAccountStatus(
                uid,
                UserStatus.ACTIVE
        );

        return ResponseEntity.noContent().build();
    }
}