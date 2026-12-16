package fr.isen.appmanagement;

import com.google.firebase.auth.FirebaseAuth;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.junit.jupiter.api.Tag;


@SpringBootTest
@Tag("integration")
class FirebaseConnectionTest {

    @Autowired
    private FirebaseAuth firebaseAuth;

    @Test
    void testFirebaseConnection() throws Exception {

        firebaseAuth.listUsers(null, 1);

        System.out.println("Connexion Firebase reussie !");
    }
}