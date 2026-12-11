package td.teladoum.baobab.firebase;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.HashMap;
import java.util.Map;

import td.teladoum.baobab.models.AppNotification;
import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.Conversation;
import td.teladoum.baobab.models.Group;
import td.teladoum.baobab.models.GroupMessage;
import td.teladoum.baobab.models.Message;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.Story;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.UserRepository;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - FirebaseHelper]
 * Cette classe centralise toutes les interactions avec les services Firebase :
 * 1. FirebaseAuth : Gestion de la connexion, inscription et authentification des utilisateurs.
 * 2. Cloud Firestore : Stockage sécurisé des profils utilisateurs et données d'administration.
 * 3. Realtime Database : Stockage en temps réel des publications (posts), messages, stories, groupes et notifications.
 */
public class FirebaseHelper {

    // Instance unique (Design Pattern Singleton) pour éviter les connexions multiples redondantes
    private static FirebaseHelper instance;
    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final FirebaseDatabase realtimeDb;

    /**
     * Constructeur privé (Singleton) : initialise les instances de Firebase et active la persistance hors-ligne.
     */
    private FirebaseHelper() {
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        realtimeDb = FirebaseDatabase.getInstance();
        try {
            // Active la mise en cache locale pour Realtime Database (fonctionnement hors-ligne)
            realtimeDb.setPersistenceEnabled(true);
            realtimeDb.getReference("conversations").keepSynced(true);
            realtimeDb.getReference("messages").keepSynced(true);
        } catch (Exception ignored) {}
    }

    /**
     * Récupère l'instance unique de FirebaseHelper de manière thread-safe.
     */
    /**
     * Retourne l'instance unique (Singleton) de FirebaseHelper.
     */
    public static synchronized FirebaseHelper getInstance() {
        if (instance == null) {
            instance = new FirebaseHelper();
        }
        return instance;
    }

    /**
     * Retourne l'instance de FirebaseAuth.
     */
    public FirebaseAuth getAuth() {
        return auth;
    }

    /**
     * Retourne l'instance de FirebaseFirestore.
     */
    public FirebaseFirestore getFirestore() {
        return firestore;
    }

    /**
     * Retourne l'instance de FirebaseDatabase.
     */
    public FirebaseDatabase getRealtimeDb() {
        return realtimeDb;
    }

    /**
     * Connexion d'un utilisateur avec son email et son mot de passe via Firebase Auth.
     */
    /**
     * Connecte un utilisateur via Firebase Auth.
     */
    public void loginUser(String email, String password, OnCompleteListener<AuthResult> listener) {
        if (email == null || password == null) return;
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(listener);
    }

    /**
     * Inscription d'un nouvel utilisateur avec email et mot de passe via Firebase Auth.
     */
    /**
     * Enregistre un utilisateur via Firebase Auth.
     */
    public void registerUser(String email, String password, OnCompleteListener<AuthResult> listener) {
        if (email == null || password == null) return;
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(listener);
    }

    /**
     * Écoute en temps réel les messages d'une conversation spécifique sur Firestore.
     */
    /**
     * Écoute les messages d'une conversation en temps réel depuis Firestore.
     */
    public ListenerRegistration listenToMessages(int conversationId, EventListener<QuerySnapshot> listener) {
        return firestore.collection("conversations")
                .document(String.valueOf(conversationId))
                .collection("messages")
                .orderBy("createdAt")
                .addSnapshotListener(listener);
    }

    /**
     * Enregistre un badge de récompense utilisateur dans Firestore.
     */
    /**
     * Enregistre un badge de récompense utilisateur dans Firestore.
     */
    public void saveRewardBadgeToFirestore(int userId, int activeBadges, long timestamp) {
        Map<String, Object> map = new HashMap<>();
        map.put("userId", userId);
        map.put("activeBadges", activeBadges);
        map.put("timestamp", timestamp);
        firestore.collection("rewards").document(userId + "_" + timestamp).set(map);
    }

    /**
     * Synchronise le jeton FCM (Cloud Messaging) pour les notifications push.
     */
    /**
     * Synchronise le jeton FCM de l'utilisateur.
     */
    public void syncFcmToken(int userId, String token) {
        if (userId <= 0 || token == null || token.isEmpty()) return;

        try {
            realtimeDb.getReference("users").child(String.valueOf(userId)).child("fcmToken").setValue(token);
            Map<String, Object> map = new HashMap<>();
            map.put("fcmToken", token);
            firestore.collection("users").document(String.valueOf(userId)).set(map, com.google.firebase.firestore.SetOptions.merge());
        } catch (Exception ignored) {}
    }

    /**
     * Supprime le jeton FCM lors de la déconnexion.
     */
    /**
     * Supprime le jeton FCM de l'utilisateur.
     */
    public void clearFcmToken(int userId) {
        if (userId <= 0) return;

        try {
            realtimeDb.getReference("users").child(String.valueOf(userId)).child("fcmToken").removeValue();
            Map<String, Object> map = new HashMap<>();
            map.put("fcmToken", null);
            firestore.collection("users").document(String.valueOf(userId)).set(map, com.google.firebase.firestore.SetOptions.merge());
        } catch (Exception ignored) {}
    }

    /**
     * Abonne l'appareil aux sujets de notification globaux (annonces et mises à jour).
     */
    /**
     * Abonne l'appareil aux topics de notification FCM.
     */
    public void subscribeToFcmTopics() {
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("announcements");
            com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("updates");
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // --- COMPTES UTILISATEURS (Synchronisation Firestore + Realtime DB) ---
    // =========================================================================

    /**
     * [MÉTHODE CLÉ - MAP UTILISATEUR]
     * Crée une Map universelle contenant toutes les informations d'un utilisateur.
     * Fournit à la fois les formats snake_case (`is_admin`, `is_super_admin`, `is_verified`, `is_fondateur`)
     * et les formats courts (`admin`, `superAdmin`, `verified`, `fondateur`) pour assurer
     * une compatibilité à 100% entre Firestore et Realtime Database, quelles que soient les requêtes.
     */
    private Map<String, Object> createUserMap(User user) {
        Map<String, Object> map = new HashMap<>();
        if (user == null) return map;
        map.put("id", user.getId());
        map.put("name", user.getName());
        map.put("first_name", user.getFirstName());
        map.put("last_name", user.getLastName());
        map.put("email", user.getEmail());
        map.put("phone", user.getPhone());
        map.put("dob", user.getDob());
        map.put("neighborhood", user.getNeighborhood());
        map.put("city", user.getCity());
        map.put("country", user.getCountry());
        map.put("profile_image", user.getProfileImage());
        map.put("profession", user.getProfession());
        map.put("relationship_status", user.getRelationshipStatus());
        map.put("gender", user.getGender());
        map.put("bio", user.getBio());

        // Récupération des rôles et statuts
        boolean isAdmin = user.isAdmin();
        boolean isSuperAdmin = user.isSuperAdmin();
        boolean isVerified = user.isVerified();
        boolean isFondateur = user.isFondateur();

        // Double formatage pour éviter toute divergence de clés entre les bases de données
        map.put("admin", isAdmin);
        map.put("is_admin", isAdmin);

        map.put("superAdmin", isSuperAdmin);
        map.put("is_super_admin", isSuperAdmin);

        map.put("verified", isVerified);
        map.put("is_verified", isVerified);

        map.put("fondateur", isFondateur);
        map.put("is_fondateur", isFondateur);

        map.put("firebaseUid", user.getFirebaseUid());
        return map;
    }

    /**
     * Synchronise le profil utilisateur dans Cloud Firestore.
     */
    /**
     * Synchronise le profil utilisateur dans Firestore.
     */
    public void syncUserProfileToFirestore(User user) {
        if (user == null || user.getId() <= 0) return;
        Map<String, Object> map = createUserMap(user);

        firestore.collection("users").document(String.valueOf(user.getId())).set(map)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        android.util.Log.e("FirebaseHelper", "Firestore user sync failed: " + task.getException().getMessage());
                    }
                });
    }

    /**
     * Synchronise le profil utilisateur dans Realtime Database.
     */
    /**
     * Synchronise les données utilisateur dans Realtime Database.
     */
    public void syncUserToRealtimeDb(User user) {
        if (user == null || user.getId() <= 0) return;
        Map<String, Object> map = createUserMap(user);

        DatabaseReference ref = realtimeDb.getReference("users").child(String.valueOf(user.getId()));
        ref.setValue(map).addOnCompleteListener(task -> {
            if (!task.isSuccessful() && task.getException() != null) {
                android.util.Log.e("FirebaseHelper", "RealtimeDB user sync failed: " + task.getException().getMessage());
            }
        });
    }

    /**
     * Synchronise l'utilisateur sur Firestore et Realtime DB avec écouteurs de succès/échec (utilisé lors de l'inscription).
     */
    public void syncUserToRealtimeDbWithListener(User user, com.google.android.gms.tasks.OnSuccessListener<Void> onSuccess, com.google.android.gms.tasks.OnFailureListener onFailure) {
        if (user == null || user.getId() <= 0) {
            if (onFailure != null) onFailure.onFailure(new IllegalArgumentException("User is null"));
            return;
        }
        Map<String, Object> map = createUserMap(user);

        firestore.collection("users").document(String.valueOf(user.getId())).set(map)
                .addOnSuccessListener(aVoid -> {
                    realtimeDb.getReference("users").child(String.valueOf(user.getId())).setValue(map)
                            .addOnSuccessListener(onSuccess)
                            .addOnFailureListener(onFailure);
                })
                .addOnFailureListener(onFailure);
    }

    /**
     * Supprime toutes les données cloud d'un utilisateur (Firestore et Realtime DB).
     */
    public void deleteUserDataFromCloud(int userId) {
        firestore.collection("users").document(String.valueOf(userId)).delete();
        realtimeDb.getReference("users").child(String.valueOf(userId)).removeValue();
    }

    /**
     * Enregistre un blocage d'utilisateur dans Realtime Database.
     */
    public void syncBlockToRealtimeDb(int blockerId, int blockedId) {
        realtimeDb.getReference("blocks").child(String.valueOf(blockerId)).child(String.valueOf(blockedId)).setValue(true);
    }

    /**
     * Enregistre une récompense utilisateur.
     */
    public void syncUserRewardToRealtimeDb(int userId, String rewardType) {
        realtimeDb.getReference("rewards").child(String.valueOf(userId)).push().setValue(rewardType);
    }

    // =========================================================================
    // --- AUTRES DONNÉES (Realtime Database exclusivement) ---
    // =========================================================================

    public void syncPostToRealtimeDb(Post post) {
        if (post == null) return;
        realtimeDb.getReference("posts").child(String.valueOf(post.getId())).setValue(post)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        android.util.Log.e("FirebaseHelper", "Post sync failed: " + task.getException().getMessage());
                    }
                });
    }

    public void syncPostToRealtimeDbWithListener(Post post, com.google.android.gms.tasks.OnSuccessListener<Void> onSuccess, com.google.android.gms.tasks.OnFailureListener onFailure) {
        if (post == null) {
            if (onFailure != null) onFailure.onFailure(new IllegalArgumentException("Post is null"));
            return;
        }
        realtimeDb.getReference("posts").child(String.valueOf(post.getId())).setValue(post)
                .addOnSuccessListener(onSuccess)
                .addOnFailureListener(onFailure);
    }

    public void deletePostFromCloud(int postId) {
        realtimeDb.getReference("posts").child(String.valueOf(postId)).removeValue();
    }

    public void syncPostReactionToRealtimeDb(int postId, int userId, String reactionType) {
        realtimeDb.getReference("post_reactions").child(String.valueOf(postId)).child(String.valueOf(userId)).setValue(reactionType);
    }

    public void syncMessageToRealtimeDb(int conversationId, Message msg) {
        if (msg == null) return;
        realtimeDb.getReference("messages").child(String.valueOf(conversationId)).child(String.valueOf(msg.getId())).setValue(msg)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        android.util.Log.e("FirebaseHelper", "Message sync failed: " + task.getException().getMessage());
                    }
                });
    }

    public void syncConversationToRealtimeDb(int convId, int user1Id, int user2Id) {
        UserRepository userRepo = new UserRepository();
        User u1 = userRepo.getUserById(user1Id);
        User u2 = userRepo.getUserById(user2Id);

        String uid1 = u1 != null ? u1.getFirebaseUid() : null;
        String uid2 = u2 != null ? u2.getFirebaseUid() : null;

        Map<String, Object> map = new HashMap<>();
        map.put("id", convId);
        map.put("user1Id", user1Id);
        map.put("user2Id", user2Id);
        map.put("participant1", user1Id);
        map.put("participant2", user2Id);
        if (uid1 != null && !uid1.isEmpty()) map.put("participant1FirebaseUid", uid1);
        if (uid2 != null && !uid2.isEmpty()) map.put("participant2FirebaseUid", uid2);

        Map<String, Boolean> participants = new HashMap<>();
        if (user1Id > 0) participants.put(String.valueOf(user1Id), true);
        if (user2Id > 0) participants.put(String.valueOf(user2Id), true);
        if (uid1 != null && !uid1.isEmpty()) participants.put(uid1, true);
        if (uid2 != null && !uid2.isEmpty()) participants.put(uid2, true);
        map.put("participants", participants);

        realtimeDb.getReference("conversations").child(String.valueOf(convId)).updateChildren(map);
        if (user1Id > 0) {
            realtimeDb.getReference("user_conversations").child(String.valueOf(user1Id)).child(String.valueOf(convId)).updateChildren(map);
        }
        if (user2Id > 0) {
            realtimeDb.getReference("user_conversations").child(String.valueOf(user2Id)).child(String.valueOf(convId)).updateChildren(map);
        }
    }

    public void syncConversationToRealtimeDb(Conversation conversation) {
        if (conversation == null) return;
        DatabaseReference conversationRef = realtimeDb
                .getReference("conversations")
                .child(String.valueOf(conversation.getId()));

        Map<String, Object> updates = new HashMap<>();
        updates.put("id", conversation.getId());
        updates.put("user1Id", conversation.getUser1Id());
        updates.put("user2Id", conversation.getUser2Id());
        updates.put("participant1", conversation.getUser1Id());
        updates.put("participant2", conversation.getUser2Id());
        updates.put("participant1FirebaseUid", conversation.getParticipant1FirebaseUid());
        updates.put("participant2FirebaseUid", conversation.getParticipant2FirebaseUid());

        Map<String, Boolean> participants = new HashMap<>();
        if (conversation.getUser1Id() > 0) participants.put(String.valueOf(conversation.getUser1Id()), true);
        if (conversation.getUser2Id() > 0) participants.put(String.valueOf(conversation.getUser2Id()), true);
        if (conversation.getParticipant1FirebaseUid() != null && !conversation.getParticipant1FirebaseUid().isEmpty()) {
            participants.put(conversation.getParticipant1FirebaseUid(), true);
        }
        if (conversation.getParticipant2FirebaseUid() != null && !conversation.getParticipant2FirebaseUid().isEmpty()) {
            participants.put(conversation.getParticipant2FirebaseUid(), true);
        }
        if (conversation.getParticipants() != null) {
            for (String p : conversation.getParticipants()) {
                if (p != null && !p.isEmpty()) participants.put(p, true);
            }
        }
        updates.put("participants", participants);

        conversationRef.updateChildren(updates);
        if (conversation.getUser1Id() > 0) {
            realtimeDb.getReference("user_conversations").child(String.valueOf(conversation.getUser1Id())).child(String.valueOf(conversation.getId())).updateChildren(updates);
        }
        if (conversation.getUser2Id() > 0) {
            realtimeDb.getReference("user_conversations").child(String.valueOf(conversation.getUser2Id())).child(String.valueOf(conversation.getId())).updateChildren(updates);
        }
    }

    public void syncMessageReactionToRealtimeDb(int messageId, int userId, String reaction) {
        realtimeDb.getReference("message_reactions").child(String.valueOf(messageId)).child(String.valueOf(userId)).setValue(reaction);
    }

    public void syncCommentToRealtimeDb(int postId, Comment commentObj) {
        if (commentObj == null) return;
        realtimeDb.getReference("post_comments").child(String.valueOf(postId)).child(String.valueOf(commentObj.getId())).setValue(commentObj)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        android.util.Log.e("FirebaseHelper", "Comment sync failed: " + task.getException().getMessage());
                    }
                });
    }

    public void syncCommentLikeToRealtimeDb(int commentId, int currentUserId) {
        realtimeDb.getReference("comment_likes").child(String.valueOf(commentId)).child(String.valueOf(currentUserId)).setValue(true);
    }

    public void syncStoryToRealtimeDb(Story story) {
        if (story == null) return;
        realtimeDb.getReference("stories").child(String.valueOf(story.getId())).setValue(story)
        .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        android.util.Log.e("FirebaseHelper", "Story sync failed: " + task.getException().getMessage());
                    }
                });
    }

    public void syncStoryReactionToRealtimeDb(int storyId, int userId, String reactionType) {
        realtimeDb.getReference("story_reactions").child(String.valueOf(storyId)).child(String.valueOf(userId)).setValue(reactionType);
    }

    public void syncStoryCommentToRealtimeDb(int storyId, int userId, String comment) {
        realtimeDb.getReference("story_comments").child(String.valueOf(storyId)).child(String.valueOf(userId)).push().setValue(comment);
    }

    public void syncGroupToRealtimeDb(Group group) {
        if (group == null) return;
        realtimeDb.getReference("groups").child(String.valueOf(group.getId())).setValue(group);
    }

    public void syncGroupMessageToRealtimeDb(int groupId, GroupMessage gMsg) {
        if (gMsg == null) return;
        realtimeDb.getReference("group_messages").child(String.valueOf(groupId)).child(String.valueOf(gMsg.getId())).setValue(gMsg)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        android.util.Log.e("FirebaseHelper", "Group message sync failed: " + task.getException().getMessage());
                    }
                });
    }

    public void syncNotificationToRealtimeDb(AppNotification notif) {
        if (notif == null) return;
        realtimeDb.getReference("notifications").child(String.valueOf(notif.getRecipientId())).child(String.valueOf(notif.getId())).setValue(notif);
    }

    public void syncFriendRequestToRealtimeDb(int senderId, int receiverId, Object item) {
        String reqKey = senderId + "_" + receiverId;
        realtimeDb.getReference("friend_requests").child(reqKey).setValue(item);
    }

    public void removeFriendRequestFromRealtimeDb(int senderId, int receiverId) {
        String reqKey = senderId + "_" + receiverId;
        realtimeDb.getReference("friend_requests").child(reqKey).removeValue();
    }

    public void syncFriendToRealtimeDb(int userId1, int userId2, boolean isFriend) {
        int u1 = Math.min(userId1, userId2);
        int u2 = Math.max(userId1, userId2);
        String key = u1 + "_" + u2;
        if (isFriend) {
            realtimeDb.getReference("friends").child(key).setValue(true);
        } else {
            realtimeDb.getReference("friends").child(key).removeValue();
        }
    }
}