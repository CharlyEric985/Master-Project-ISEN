package fr.isen.appmanagement.repository;

import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.DocumentSnapshot;

import fr.isen.appmanagement.model.User;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ExecutionException;
import fr.isen.appmanagement.model.UserStatus;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.FieldValue;

@Repository
@RequiredArgsConstructor
public class UserRepository {

    private final Firestore firestore;

    private static final String COLLECTION = "users";

    public User create(User user)
            throws ExecutionException, InterruptedException {

        firestore.collection(COLLECTION)
                .document(user.getUid())
                .create(user)
                .get();

        return user;
    }

    public Optional<User> findByUid(String uid)
            throws ExecutionException, InterruptedException {

        DocumentSnapshot document = firestore
                .collection(COLLECTION)
                .document(uid)
                .get()
                .get();

        return Optional.ofNullable(document.toObject(User.class));
    }

    public User update(User user)
            throws ExecutionException, InterruptedException {

        firestore.collection(COLLECTION)
                .document(user.getUid())
                .set(user)
                .get();

        return user;
    }

    public void deleteByUid(String uid)
            throws ExecutionException, InterruptedException {

        firestore.collection(COLLECTION)
                .document(uid)
                .delete()
                .get();
    }
    public boolean updateStatus(String uid, UserStatus status)
        throws ExecutionException, InterruptedException {

        DocumentReference ref = firestore
                .collection(COLLECTION)
                .document(uid);

        return firestore.runTransaction(transaction -> {

                DocumentSnapshot snapshot = transaction.get(ref).get();

                if (!snapshot.exists()) {
                return false;
                }

                String currentStatus = snapshot.getString("status");

                if (!"ACTIVE".equals(currentStatus)
                        && !"DEACTIVATED".equals(currentStatus)) {
                return false;
                }

                transaction.update(
                        ref,
                        "status", status.name(),
                        "updatedAt", FieldValue.serverTimestamp()
                );

                return true;

        }).get();
        }
}