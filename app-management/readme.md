# AppManagement — Gestion des utilisateurs et des accès

## 1. Présentation

AppManagement est un microservice développé avec Spring Boot,
responsable de la gestion des utilisateurs, de l'orchestration
de l'authentification et du contrôle des accès à l'application.

Firebase Authentication est utilisé comme Identity Provider (IdP),
tandis que Firestore assure le stockage des profils utilisateurs
et des informations métier.

## 2. Architecture

```mermaid
flowchart TD
    A[Ionic / Angular] --> B[API Gateway]
    B --> C[AppManagement - Spring Boot]
    C --> D[Firebase Authentication]
    C --> E[Firestore]
    C --> F[Autres microservices]
```

## 3. Justification du choix architectural

Firebase Authentication fournit nativement des API REST permettant
d'effectuer l'inscription et la connexion directement depuis
une application cliente.

Cependant, nous avons choisi de centraliser ces opérations
au sein du microservice AppManagement.

Ce choix repose sur les principes suivants :

### 3.1. Centralisation des accès

AppManagement constitue le point de contrôle des requêtes
applicatives provenant du frontend, derrière l'API Gateway.

### 3.2. Contrôle des règles métier

Le backend permet d'appliquer les règles propres à l'application :

- Vérification des rôles autorisés lors de l'inscription.
- Vérification du statut du compte lors de la connexion.
- Gestion de l'activation et de la désactivation des comptes.
- Restriction des opérations administratives.
- Contrôle des permissions utilisateurs.

### 3.3. Cohérence des données

AppManagement coordonne les opérations entre Firebase
Authentication et Firestore.

Lors de l'inscription :

1. Création de l'identité dans Firebase Authentication.
2. Récupération de l'UID Firebase.
3. Création du profil utilisateur dans Firestore.
4. Activation du compte Firebase.

Cette orchestration permet de limiter les incohérences
entre l'identité et le profil métier de l'utilisateur.

### 3.4. Réduction du couplage

Le frontend communique avec une API applicative standardisée
plutôt qu'avec les API spécifiques de Firebase Authentication.

Cette approche réduit le couplage avec le fournisseur
d'identité et facilite son éventuel remplacement,
sans toutefois supprimer toute dépendance à Firebase.

### 3.5. Gestion centralisée des erreurs

AppManagement permet de standardiser les réponses HTTP
et les erreurs retournées au frontend.

### 3.6. Supervision et gouvernance

La centralisation des opérations facilite l'intégration
des mécanismes suivants :

- Audit des accès.
- Monitoring.
- Journalisation des événements.
- Limitation des tentatives de connexion.
- Gestion des autorisations RBAC.

## 4. Répartition des responsabilités

| Composant | Responsabilités |
|---|---|
| Firebase Authentication | Identités, mots de passe, authentification et tokens JWT |
| Firebase Admin SDK | Administration des identités et vérification des tokens |
| Firestore | Profils utilisateurs, rôles et statuts |
| AppManagement | Orchestration, règles métier et contrôle des accès |
| API Gateway | Point d'entrée des API applicatives |
| Ionic / Angular | Interface utilisateur |

## 5. Avantages et inconvénients

### Avantages

- Centralisation des règles métier.
- Meilleure maîtrise des opérations utilisateurs.
- Séparation des responsabilités.
- Réduction du couplage entre le frontend et Firebase.
- Standardisation des réponses API.
- Facilitation de l'audit et du monitoring.

### Inconvénients

- Latence supplémentaire liée au passage par le backend.
- Davantage de code à maintenir.
- Charge supplémentaire sur AppManagement.
- Transit des mots de passe par le backend.
- Absence de transaction atomique entre Firebase Auth et Firestore.

## 6. Mesures de sécurité

- Utilisation obligatoire de HTTPS en production.
- Aucun stockage des mots de passe dans Firestore.
- Aucune journalisation des mots de passe ou des tokens.
- Utilisation de Firebase Authentication pour générer les JWT.
- Vérification systématique des JWT sur les routes protégées.
- Contrôle des accès basé sur les rôles (RBAC).
- Vérification du statut des comptes.
- Principe du moindre privilège (IAM).
- Utilisation des Application Default Credentials (ADC).
- Utilisation d'un Service Account dédié sur Cloud Run.
- Interdiction de versionner les credentials dans Git.

Les appels directs aux API Firebase restent techniquement
possibles. AppManagement doit donc contrôler systématiquement
l'identité, le rôle et le statut de chaque utilisateur avant
d'autoriser un accès aux fonctionnalités métier.

## 7. Technologies utilisées

- Java 21
- Spring Boot
- Spring Security
- Firebase Authentication
- Firebase Admin SDK
- Cloud Firestore
- Maven
- Lombok

### Infrastructure cible

- Docker
- Google Cloud Run
- Google Cloud API Gateway
- Google Cloud IAM

## 8. État d'implémentation

- [x] Configuration Spring Boot
- [x] Intégration Firebase Authentication
- [x] Intégration Firestore
- [x] Inscription des utilisateurs
- [x] Connexion des utilisateurs
- [x] Configuration CORS
- [ ] Vérification des JWT sur les routes protégées
- [ ] Firebase Custom Claims
- [ ] Autorisations RBAC
- [ ] Activation des comptes réservée aux administrateurs
- [ ] Gestion du renouvellement des tokens
- [ ] Audit et monitoring
- [ ] Gestion des échecs partiels d'inscription
- [ ] Dockerisation
- [ ] Déploiement sur Cloud Run

## 9. Conclusion

Le choix de centraliser l'authentification dans AppManagement
est un choix architectural motivé par la maîtrise des règles
métier, la gouvernance des accès et la cohérence des données.

Firebase Authentication reste entièrement responsable
de l'authentification, tandis qu'AppManagement assure
l'orchestration et les autorisations applicatives.

L'objectif n'est donc pas de réimplémenter Firebase Authentication,
mais de l'intégrer dans une architecture microservices maîtrisée.