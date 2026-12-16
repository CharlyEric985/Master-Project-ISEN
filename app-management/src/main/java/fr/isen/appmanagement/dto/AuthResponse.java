package fr.isen.appmanagement.dto;

import fr.isen.appmanagement.model.Role;
import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthResponse {

    private String uid;

    private String firstName;

    private String lastName;

    private String email;

    private Role role;

    private String idToken;

    private String refreshToken;

    private long expiresIn;
}