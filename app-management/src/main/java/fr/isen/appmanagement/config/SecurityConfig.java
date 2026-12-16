
package fr.isen.appmanagement.config;

import com.google.firebase.auth.FirebaseAuth;

import fr.isen.appmanagement.repository.UserRepository;
import fr.isen.appmanagement.security.FirebaseAuthenticationFilter;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            FirebaseAuth firebaseAuth,
            UserRepository userRepository)
            throws Exception {

        http

            // Configuration CORS.
            .cors(cors -> cors
                .configurationSource(corsConfigurationSource())
            )

            // API REST stateless utilisant des Bearer Tokens.
            .csrf(AbstractHttpConfigurer::disable)

            // Désactivation des mécanismes standards
            // non utilisés par notre authentification Firebase.
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)

            // Aucune session HTTP.
            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            // Gestion des erreurs d'authentification
            // et d'autorisation.
            .exceptionHandling(exception -> exception

                .authenticationEntryPoint(
                    (request, response, error) ->
                        response.setStatus(401)
                )

                .accessDeniedHandler(
                    (request, response, error) ->
                        response.setStatus(403)
                )
            )

            .authorizeHttpRequests(auth -> auth

                // Traitement interne des erreurs.
                .dispatcherTypeMatchers(
                    DispatcherType.ERROR
                ).permitAll()

                // Requêtes CORS preflight.
                .requestMatchers(
                    HttpMethod.OPTIONS, "/**"
                ).permitAll()

                // Vérification de santé du microservice.
                // Cloud Run reste protégé par IAM.
                .requestMatchers(
                    HttpMethod.GET,
                    "/actuator/health"
                ).permitAll()

                // Inscription et connexion sans JWT Firebase.
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/register",
                    "/api/auth/login"
                ).permitAll()

                // Vérification interne du JWT.
                // Le contrôleur valide lui-même le token.
                .requestMatchers(
                    HttpMethod.GET,
                    "/internal/auth/verify"
                ).permitAll()

                // Vérification externe de l'authentification.
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/auth/verify"
                ).authenticated()

                // Routes réservées aux propriétaires.
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/test/owner"
                ).hasAuthority("ROLE_OWNER")

                // Routes réservées aux collectionneurs.
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/test/collector"
                ).hasAuthority("ROLE_COLLECTOR")

                // Routes communes aux deux rôles.
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/test/common"
                ).hasAnyAuthority(
                    "ROLE_OWNER",
                    "ROLE_COLLECTOR"
                )

                // Administration des comptes utilisateurs.
                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/auth/activate/*",
                    "/api/auth/deactivate/*"
                ).hasAuthority("ROLE_SUPER_ADMIN")

                // Refuser toutes les routes non déclarées.
                .anyRequest().denyAll()
            )

            // Authentification Firebase.
            .addFilterBefore(
                new FirebaseAuthenticationFilter(
                    firebaseAuth,
                    userRepository
                ),
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration config =
                new CorsConfiguration();

        config.setAllowedOrigins(List.of(
            "http://localhost:8100",
            "http://localhost:4200",
            "http://127.0.0.1:8100"
        ));

        config.setAllowedMethods(List.of(
            "GET",
            "POST",
            "PUT",
            "PATCH",
            "DELETE",
            "OPTIONS"
        ));

        config.setAllowedHeaders(List.of(
            "Authorization",
            "Content-Type",
            "Accept",
            "x-api-key"
        ));

        config.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration(
            "/api/**",
            config
        );

        return source;
    }
}
