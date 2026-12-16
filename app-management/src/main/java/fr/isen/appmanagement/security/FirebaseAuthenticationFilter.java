
package fr.isen.appmanagement.security;

import com.google.firebase.auth.AuthErrorCode;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;

import fr.isen.appmanagement.model.Role;
import fr.isen.appmanagement.model.User;
import fr.isen.appmanagement.model.UserStatus;
import fr.isen.appmanagement.repository.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * Filtre responsable de l'authentification Firebase
 * et de l'intégration des rôles dans Spring Security.
 *
 * Compatible avec :
 * - Le développement local
 * - Cloud Run
 * - Google Cloud API Gateway
 */
public class FirebaseAuthenticationFilter
        extends OncePerRequestFilter {

    private final FirebaseAuth firebaseAuth;
    private final UserRepository userRepository;

    public FirebaseAuthenticationFilter(
            FirebaseAuth firebaseAuth,
            UserRepository userRepository) {

        this.firebaseAuth = firebaseAuth;
        this.userRepository = userRepository;
    }

    /**
     * Exclure les endpoints publics et les routes internes.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {

        String path = request.getServletPath();
        String method = request.getMethod();

        return !path.startsWith("/api/")
                || "OPTIONS".equals(method)
                || ("POST".equals(method)
                    && (path.equals("/api/auth/login")
                    || path.equals("/api/auth/register")));
    }

    /**
     * Récupérer le JWT Firebase original.
     *
     * API Gateway : X-Forwarded-Authorization
     * Accès direct : Authorization
     */
    private String resolveToken(HttpServletRequest request) {

        String authorization =
                request.getHeader("X-Forwarded-Authorization");

        // Compatibilité avec les appels directs et locaux.
        if (authorization == null || authorization.isBlank()) {

            authorization =
                    request.getHeader("Authorization");
        }

        if (authorization == null
                || !authorization.startsWith("Bearer ")) {

            return null;
        }

        String token = authorization.substring(7).trim();

        return token.isEmpty() ? null : token;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        // 1. Récupérer le JWT Firebase.
        String token = resolveToken(request);

        if (token == null) {

            response.setStatus(
                    HttpServletResponse.SC_UNAUTHORIZED
            );

            return;
        }

        try {

            // 2. Vérifier la signature, l'expiration,
            // le projet Firebase et la révocation du JWT.
            FirebaseToken decodedToken =
                    firebaseAuth.verifyIdToken(token, true);

            // 3. Récupérer l'identité et le rôle signé.
            String uid = decodedToken.getUid();

            Object roleClaim =
                    decodedToken.getClaims().get("role");

            // 4. Vérifier que le rôle est autorisé.
            if (!Role.ROLE_OWNER.name().equals(roleClaim)
                    && !Role.ROLE_COLLECTOR.name().equals(roleClaim)
                    && !Role.ROLE_SUPER_ADMIN.name().equals(roleClaim)) {

                response.setStatus(
                        HttpServletResponse.SC_FORBIDDEN
                );

                return;
            }

            String role = roleClaim.toString();

            // 5. Vérifier le profil dans Firestore.
            User user = userRepository.findByUid(uid)
                    .orElse(null);

            // Refuser les comptes inexistants ou non actifs.
            if (user == null
                    || user.getStatus() != UserStatus.ACTIVE) {

                response.setStatus(
                        HttpServletResponse.SC_FORBIDDEN
                );

                return;
            }

            // Vérifier la cohérence Firebase / Firestore.
            if (user.getRole() == null
                    || !user.getRole().name().equals(role)) {

                response.setStatus(
                        HttpServletResponse.SC_FORBIDDEN
                );

                return;
            }

            // 6. Construire l'identité Spring Security.
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            uid,
                            null,
                            List.of(
                                new SimpleGrantedAuthority(role)
                            )
                    );

            // 7. Enregistrer l'identité authentifiée.
            SecurityContext context =
                    SecurityContextHolder.createEmptyContext();

            context.setAuthentication(authentication);

            SecurityContextHolder.setContext(context);

        } catch (IllegalArgumentException e) {

            response.setStatus(
                    HttpServletResponse.SC_UNAUTHORIZED
            );

            return;

        } catch (FirebaseAuthException e) {

            AuthErrorCode code = e.getAuthErrorCode();

            if (code == AuthErrorCode.INVALID_ID_TOKEN
                    || code == AuthErrorCode.EXPIRED_ID_TOKEN
                    || code == AuthErrorCode.REVOKED_ID_TOKEN
                    || code == AuthErrorCode.USER_DISABLED
                    || code == AuthErrorCode.USER_NOT_FOUND) {

                response.setStatus(
                        HttpServletResponse.SC_UNAUTHORIZED
                );

            } else {

                response.setStatus(
                        HttpServletResponse.SC_SERVICE_UNAVAILABLE
                );
            }

            return;

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            response.setStatus(
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE
            );

            return;

        } catch (ExecutionException e) {

            response.setStatus(
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE
            );

            return;
        }

        // 8. Appliquer les règles RBAC de SecurityConfig.
        filterChain.doFilter(request, response);
    }
}
