package fr.isen.appmanagement;

import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Tag("integration")
class FirestoreConnectionTest {

    @Autowired
    private Firestore firestore;

    @Test
    void testFirestoreConnection() throws Exception {

        DocumentReference document = firestore
                .collection("_test")
                .document();

        try {
            // Ecriture
            document.set(Map.of(
                    "message", "Hello Firestore"
            )).get();

            // Lecture
            DocumentSnapshot snapshot = document.get().get();

            assertTrue(snapshot.exists());
            assertEquals(
                    "Hello Firestore",
                    snapshot.getString("message")
            );

            System.out.println("Firestore : connexion reussie !");
        } finally {
            // Suppression du document de test
            document.delete().get();
        }
    }
}