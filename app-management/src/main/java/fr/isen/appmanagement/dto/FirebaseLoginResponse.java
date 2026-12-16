package fr.isen.appmanagement.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class FirebaseLoginResponse {

    private String localId;
    private String email;
    private String idToken;
    private String refreshToken;
    private String expiresIn;
}