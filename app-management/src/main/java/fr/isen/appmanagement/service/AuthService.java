package fr.isen.appmanagement.service;

import com.google.cloud.Timestamp;
import com.google.firebase.auth.AuthErrorCode;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.UserRecord;

import fr.isen.appmanagement.dto.AuthResponse;
import fr.isen.appmanagement.dto.FirebaseLoginResponse;
import fr.isen.appmanagement.dto.LoginRequest;
import fr.isen.appmanagement.dto.RegisterRequest;
import fr.isen.appmanagement.model.Role;
import fr.isen.appmanagement.model.User;
import fr.isen.appmanagement.model.UserStatus;
import fr.isen.appmanagement.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Service responsable de la gestion des comptes utilisateurs.
 *
 * Fonctionnalités :
 * - Inscription
 * - Connexion
 * - Activation du compte
 * - Désactivation du compte
 *
 * Firebase Authentication : identités, mots de passe et tokens.
 * Firestore : profils, rôles et statuts des utilisateurs.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    // SDK Firebase Admin pour gérer les identités.
    private final FirebaseAuth firebaseAuth;

    // Repository pour accéder aux profils dans Firestore.
    private final UserRepository userRepository;

    // Clé API Firebase récupérée depuis application.properties.
    @Value("${firebase.api-key}")
    private String firebaseApiKey;

    // Client HTTP permettant de communiquer avec Firebase REST API.
    private final RestClient restClient = RestClient.builder()
            .baseUrl("https://identitytoolkit.googleapis.com")
            .build();


    // =========================================================
    // INSCRIPTION
    // =========================================================

    /**
     * Crée une identité dans Firebase Authentication
     * et enregistre le profil utilisateur dans Firestore.
     */
    public User register(RegisterRequest request) {

        // 1. Vérifier que le rôle est autorisé à l'inscription.
        if (request.getRole() != Role.ROLE_OWNER
                && request.getRole() != Role.ROLE_COLLECTOR) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Role non autorise"
            );
        }

        try {

            // 2. Préparer la création du compte Firebase.
            // Le compte est temporairement désactivé
            // jusqu'à la création du profil Firestore.
            UserRecord.CreateRequest firebaseRequest =
                    new UserRecord.CreateRequest()
                            .setEmail(request.getEmail())
                            .setPassword(request.getPassword())
                            .setDisplayName(
                                    request.getFirstName() + " "
                                    + request.getLastName()
                            )
                            .setEmailVerified(false)
                            .setDisabled(true);

            // Créer l'identité dans Firebase Authentication.
            UserRecord firebaseUser =
                    firebaseAuth.createUser(firebaseRequest);

            // 3. Construire le profil métier de l'utilisateur.
            User user = new User();

            user.setUid(firebaseUser.getUid());
            user.setFirstName(request.getFirstName());
            user.setLastName(request.getLastName());
            user.setEmail(firebaseUser.getEmail());
            user.setPhone(request.getPhone());
            user.setRole(request.getRole());
            user.setStatus(UserStatus.ACTIVE);

            // Initialiser les dates de création et de modification.
            Timestamp now = Timestamp.now();

            user.setCreatedAt(now);
            user.setUpdatedAt(now);

                // 4. Enregistrer le profil dans Firestore.
                userRepository.create(user);

                // 5. Associer le rôle applicatif à l'identité Firebase.
                // Ce rôle sera intégré aux prochains JWT émis par Firebase.
                firebaseAuth.setCustomUserClaims(
                        user.getUid(),
                        Map.of("role", user.getRole().name())
                );

                // 6. Activer le compte Firebase uniquement après
                // la création du profil et l'attribution du rôle.
                firebaseAuth.updateUser(
                        new UserRecord.UpdateRequest(user.getUid())
                                .setDisabled(false)
                );

        return user;

        } catch (FirebaseAuthException e) {

            // Vérifier si l'adresse email est déjà utilisée.
            if (e.getAuthErrorCode()
                    == AuthErrorCode.EMAIL_ALREADY_EXISTS) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cette adresse email est deja utilisee"
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Erreur Firebase Authentication"
            );

        } catch (InterruptedException e) {

            // Restaurer l'état d'interruption du thread.
            Thread.currentThread().interrupt();

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Inscription interrompue"
            );

        } catch (ExecutionException e) {

            // Une erreur Firestore peut laisser un compte Firebase
            // temporairement désactivé.
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Erreur lors de l'enregistrement du profil"
            );
        }
    }


    // =========================================================
    // CONNEXION
    // =========================================================

    /**
     * Authentifie l'utilisateur avec Firebase et retourne
     * son profil ainsi que ses tokens si son compte est actif.
     */
    public AuthResponse login(LoginRequest request) {

        try {

            // 1. Vérifier les identifiants auprès de Firebase.
            FirebaseLoginResponse response =
                    authenticateFirebase(request);

            // 2. Récupérer le profil utilisateur dans Firestore
            // à partir de l'UID retourné par Firebase.
            User user = userRepository
                    .findByUid(response.getLocalId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Profil utilisateur introuvable"
                    ));

            // 3. Vérifier que le compte est actif.
            // Les comptes désactivés ou suspendus sont refusés.
            if (user.getStatus() != UserStatus.ACTIVE) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Compte non actif"
                );
            }

            // 4. Retourner le profil et les tokens Firebase.
            // AppManagement ne génère pas lui-même les JWT.
            return new AuthResponse(
                    user.getUid(),
                    user.getFirstName(),
                    user.getLastName(),
                    user.getEmail(),
                    user.getRole(),
                    response.getIdToken(),
                    response.getRefreshToken(),
                    Long.parseLong(response.getExpiresIn())
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Connexion interrompue"
            );

        } catch (ExecutionException e) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Erreur Firestore"
            );
        }
    }


    // =========================================================
    // ACTIVATION ET DESACTIVATION DU COMPTE
    // =========================================================

        /**
         * Permet au SUPER_ADMIN de modifier le statut d'un compte.
         *
         * L'identité de l'administrateur est vérifiée par Spring Security.
         * Le compte cible est identifié par son UID Firebase.
         */
        public void changeAccountStatus(
                String uid,
                UserStatus status) {

        // Vérifier que le statut demandé est autorisé.
        if (status != UserStatus.ACTIVE
                && status != UserStatus.DEACTIVATED) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Statut non autorise"
                );
        }

        try {

                // Récupérer le compte cible dans Firestore.
                User user = userRepository.findByUid(uid)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Utilisateur introuvable"
                        ));

                // Interdire la modification des comptes SUPER_ADMIN.
                if (user.getRole() == Role.ROLE_SUPER_ADMIN) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Modification d'un administrateur interdite"
                );
                }

                // Mettre à jour le statut du compte dans Firestore.
                boolean updated = userRepository.updateStatus(
                        uid,
                        status
                );

                // Vérifier que la modification a réussi.
                if (!updated) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Modification du compte non autorisee"
                );
                }

        } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Operation interrompue"
                );

        } catch (ExecutionException e) {

                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Erreur Firestore"
                );
        }
        }


    // =========================================================
    // AUTHENTIFICATION FIREBASE
    // =========================================================

    /**
     * Méthode privée permettant de vérifier les identifiants
     * auprès de Firebase Authentication REST API.
     *
     * Cette méthode est mutualisée pour :
     * - La connexion
     * - L'activation du compte
     * - La désactivation du compte
     */
    private FirebaseLoginResponse authenticateFirebase(
            LoginRequest request) {

        try {

            // 1. Envoyer les identifiants à Firebase via HTTPS.
            FirebaseLoginResponse response = restClient.post()
                    .uri(
                            "/v1/accounts:signInWithPassword?key={key}",
                            firebaseApiKey
                    )
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "email", request.getEmail(),
                            "password", request.getPassword(),
                            "returnSecureToken", true
                    ))
                    .retrieve()
                    .body(FirebaseLoginResponse.class);

            // 2. Vérifier la validité de la réponse Firebase.
            if (response == null || response.getLocalId() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Reponse Firebase invalide"
                );
            }

            // Retourner les informations et les tokens Firebase.
            return response;

        } catch (RestClientResponseException e) {

            // 3. Récupérer l'erreur retournée par Firebase.
            String error = e.getResponseBodyAsString();

            // Retourner un message générique en cas
            // d'identifiants incorrects ou de compte désactivé.
            if (error.contains("INVALID_LOGIN_CREDENTIALS")
                    || error.contains("INVALID_PASSWORD")
                    || error.contains("EMAIL_NOT_FOUND")
                    || error.contains("USER_DISABLED")) {

                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Identifiants invalides"
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Erreur Firebase Authentication"
            );

        } catch (RestClientException e) {

            // Gérer les problèmes de communication avec Firebase.
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Firebase indisponible"
            );
        }
    }
}