package td.teladoum.baobab.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - SessionManager]
 * Cette classe gère la persistance de la session de l'utilisateur sur l'appareil (stockage local).
 * Elle utilise {@link SharedPreferences}, qui est l'outil natif d'Android pour stocker de petites paires
 * de clés/valeurs (état de connexion, identifiant utilisateur, nom, mode sombre, PIN privé, etc.).
 */
public class SessionManager {

    // Nom du fichier de préférences partagées sur l'appareil
    private static final String PREF_NAME = "BaobabSession";

    // Clés d'identification des données stockées
    private static final String KEY_IS_LOGGED_IN = "isLoggedIn";
    private static final String KEY_USER_ID = "userId";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_NAME = "name";
    private static final String KEY_PROFILE_IMAGE = "profileImage";
    private static final String KEY_ADS_ENABLED = "adsEnabled";
    private static final String KEY_PRIVATE_PIN = "privatePin";
    private static final String KEY_ACTIVE_BADGES = "activeBadges_";
    private static final String KEY_PROFILE_CREATED = "profileCreated";

    private final SharedPreferences prefs;
    private final SharedPreferences.Editor editor;

    /**
     * Constructeur : Initialise SharedPreferences en mode privé (accessible uniquement par l'application).
     */
    public SessionManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = prefs.edit();
    }

    /**
     * Crée une session utilisateur de base lors de la connexion.
     */
    public void createSession(int userId, String email, String name) {
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putInt(KEY_USER_ID, userId);
        editor.putString(KEY_EMAIL, email);
        editor.putString(KEY_NAME, name);
        editor.apply(); // Enregistre les modifications de manière asynchrone (recommandé par rapport à commit())
    }

    /**
     * Crée une session complète avec l'image de profil.
     */
    public void createSession(int userId, String name, String email, String profileImage) {
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putInt(KEY_USER_ID, userId);
        editor.putString(KEY_NAME, name);
        editor.putString(KEY_EMAIL, email);
        editor.putString(KEY_PROFILE_IMAGE, profileImage);
        editor.apply();
    }

    /**
     * Crée une session complète incluant l'identifiant unique Firebase (UID).
     */
    public void createSession(int userId, String name, String email, String profileImage, String firebaseUid) {
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putInt(KEY_USER_ID, userId);
        editor.putString(KEY_NAME, name);
        editor.putString(KEY_EMAIL, email);
        editor.putString(KEY_PROFILE_IMAGE, profileImage);
        editor.putString("firebaseUid", firebaseUid);
        editor.apply();
    }

    /**
     * Vérifie si un utilisateur est actuellement connecté.
     */
    public boolean isLoggedIn() {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false);
    }

    /**
     * Récupère l'ID de l'utilisateur connecté (retourne -1 si aucun utilisateur n'est connecté).
     */
    public int getUserId() {
        return prefs.getInt(KEY_USER_ID, -1);
    }

    /**
     * Récupère l'email de l'utilisateur connecté.
     */
    public String getEmail() {
        return prefs.getString(KEY_EMAIL, "");
    }

    /**
     * Récupère le nom de l'utilisateur connecté.
     */
    public String getName() {
        return prefs.getString(KEY_NAME, "");
    }

    /**
     * Récupère l'URL ou le chemin de l'image de profil locale.
     */
    public String getProfileImage() {
        return prefs.getString(KEY_PROFILE_IMAGE, "");
    }

    /**
     * Met à jour l'image de profil dans la session locale.
     */
    public void setProfileImage(String profileImage) {
        editor.putString(KEY_PROFILE_IMAGE, profileImage);
        editor.apply();
    }

    public boolean isAdsEnabled() {
        return prefs.getBoolean(KEY_ADS_ENABLED, true);
    }

    public void setAdsEnabled(boolean enabled) {
        editor.putBoolean(KEY_ADS_ENABLED, enabled);
        editor.apply();
    }

    /**
     * Vérifie si l'utilisateur a configuré un code PIN pour protéger ses conversations privées.
     */
    public boolean hasPrivatePin() {
        String pin = getPrivatePin();
        return pin != null && !pin.trim().isEmpty();
    }

    public String getPrivatePin() {
        return prefs.getString(KEY_PRIVATE_PIN, "");
    }

    public void setPrivatePin(String pin) {
        editor.putString(KEY_PRIVATE_PIN, pin);
        editor.apply();
    }

    public void saveActiveBadges(int userId, int count) {
        editor.putInt(KEY_ACTIVE_BADGES + userId, count);
        editor.apply();
    }

    public int getActiveBadges(int userId) {
        return prefs.getInt(KEY_ACTIVE_BADGES + userId, 0);
    }

    public boolean isProfileCreated() {
        return prefs.getBoolean(KEY_PROFILE_CREATED, false);
    }

    public void setProfileCreated(boolean created) {
        editor.putBoolean(KEY_PROFILE_CREATED, created);
        editor.apply();
    }

    /**
     * Déconnecte l'utilisateur en effaçant toutes les données stockées dans SharedPreferences.
     */
    public void logout() {
        editor.clear();
        editor.commit(); // Utilise commit() ici pour s'assurer que le nettoyage est immédiat
    }

    /**
     * Vérifie si le mode sombre est activé.
     */
    public boolean isDarkMode() {
        return prefs.getBoolean("dark_mode", false);
    }

    /**
     * Active ou désactive le mode sombre et applique le thème dynamiquement sur l'application.
     */
    public void setDarkMode(boolean darkMode) {
        editor.putBoolean("dark_mode", darkMode);
        editor.apply();
        int targetMode = darkMode ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO;
        AppCompatDelegate.setDefaultNightMode(targetMode);
    }

    /**
     * Récupère la liste des IDs de publications enregistrées (favoris/bookmarks) pour un utilisateur.
     */
    public java.util.Set<String> getSavedPostIds(int userId) {
        return prefs.getStringSet("savedPosts_" + userId, new java.util.HashSet<>());
    }

    /**
     * Enregistre l'ID d'une publication dans les favoris de l'utilisateur.
     */
    public void savePostId(int userId, String postId) {
        java.util.Set<String> set = new java.util.HashSet<>(getSavedPostIds(userId));
        set.add(postId);
        editor.putStringSet("savedPosts_" + userId, set);
        editor.apply();
    }

    /**
     * Retire un ID de publication des favoris.
     */
    public void removeSavedPostId(int userId, String postId) {
        java.util.Set<String> set = new java.util.HashSet<>(getSavedPostIds(userId));
        set.remove(postId);
        editor.putStringSet("savedPosts_" + userId, set);
        editor.apply();
    }

    /**
     * Vérifie si une publication est déjà enregistrée dans les favoris.
     */
    public boolean isPostSaved(int userId, String postId) {
        return getSavedPostIds(userId).contains(postId);
    }
}
