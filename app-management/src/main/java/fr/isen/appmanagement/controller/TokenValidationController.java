
package fr.isen.appmanagement.controller;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.AuthErrorCode;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
public class TokenValidationController {

    private final FirebaseAuth firebaseAuth;

    public TokenValidationController(FirebaseAuth firebaseAuth) {
        this.firebaseAuth = firebaseAuth;
    }

    /**
     * Validation interne pour NGINX local.
     * Cet endpoint n'est pas traité par le filtre Firebase.
     */
    @GetMapping("/internal/auth/verify")
    public ResponseEntity<Void> verifyInternalToken(
            @RequestHeader(
                value = "Authorization",
                required = false
            ) String authorization) {

        if (authorization == null ||
                !authorization.startsWith("Bearer ")) {

            return ResponseEntity.status(401).build();
        }

        String token = authorization.substring(7).trim();

        try {

            firebaseAuth.verifyIdToken(token);

            return ResponseEntity.noContent().build();

        } catch (IllegalArgumentException e) {

            return ResponseEntity.status(401).build();

        } catch (FirebaseAuthException e) {

            AuthErrorCode code = e.getAuthErrorCode();

            if (code == AuthErrorCode.INVALID_ID_TOKEN ||
                code == AuthErrorCode.EXPIRED_ID_TOKEN) {

                return ResponseEntity.status(401).build();
            }

            return ResponseEntity.status(503).build();
        }
    }

    /**
     * Validation de la session utilisateur.
     *
     * Le JWT, le rôle et le statut du compte sont
     * déjà vérifiés par FirebaseAuthenticationFilter.
     *
     * Compatible avec NGINX local et API Gateway GCP.
     */
    @GetMapping("/api/auth/verify")
    public ResponseEntity<Void> verifyToken(
            Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            return ResponseEntity.status(401).build();
        }

        return ResponseEntity.noContent().build();
    }
}
