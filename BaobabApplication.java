package td.teladoum.baobab;

import android.app.Application;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.firebase.database.FirebaseDatabase;

import dagger.hilt.android.HiltAndroidApp;
import td.teladoum.baobab.helpers.AnalyticsHelper;
import td.teladoum.baobab.helpers.PresenceManager;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Classe Application globale pour initialiser les préférences (ex: Mode Sombre global).
 */
@HiltAndroidApp
public class BaobabApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            FirebaseDatabase.getInstance().setPersistenceEnabled(true);
        } catch (Exception ignored) {}

        try {
            long appID = 384411590L;
            String appSign = "340379f0d83fde2c97552b9fa9cc9f786d1620b53820af62badc99055fd71c67";
            SessionManager sessionManager = new SessionManager(this);
            if (sessionManager.isLoggedIn()) {
                String userId = String.valueOf(sessionManager.getUserId());
                String userName = sessionManager.getName() != null ? sessionManager.getName() : "User " + userId;
                com.zegocloud.uikit.prebuilt.call.ZegoUIKitPrebuiltCallService.init(
                        this, appID, appSign, userId, userName,
                        new com.zegocloud.uikit.prebuilt.call.invite.ZegoUIKitPrebuiltCallInvitationConfig()
                );
                if (com.zegocloud.uikit.ZegoUIKit.getLocalUser() != null) {
                    com.zegocloud.uikit.ZegoUIKit.getLocalUser().avatar = sessionManager.getProfileImage();
                }
            }
        } catch (Exception ignored) {}

        try {
            com.google.android.gms.ads.MobileAds.initialize(this, initializationStatus -> {});
        } catch (Exception ignored) {}

        try {
            SharedPreferences prefs = getSharedPreferences("MessagesSession", MODE_PRIVATE);
            boolean darkMode = prefs.getBoolean("dark_mode", false);
            int targetMode = darkMode ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO;
            if (AppCompatDelegate.getDefaultNightMode() != targetMode) {
                AppCompatDelegate.setDefaultNightMode(targetMode);
            }
        } catch (Exception ignored) {}

        try {
            PresenceManager.init(this);
            AnalyticsHelper.logAppOpen(this);
            
            // Enregistrement du Worker de synchronisation en arrière-plan (WorkManager)
            androidx.work.Constraints constraints = new androidx.work.Constraints.Builder()
                    .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                    .build();
            androidx.work.PeriodicWorkRequest syncRequest = new androidx.work.PeriodicWorkRequest.Builder(
                    td.teladoum.baobab.workers.BaobabSyncWorker.class,
                    15, java.util.concurrent.TimeUnit.MINUTES
            ).setConstraints(constraints).build();
            androidx.work.WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                    "BaobabCloudSync",
                    androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                    syncRequest
            );

            new Thread(() -> {
                try {
                    SessionManager sessionManager = new SessionManager(this);
                    if (sessionManager.isLoggedIn()) {
                        AnalyticsHelper.setCrashlyticsUserContext(sessionManager.getUserId(), sessionManager.getEmail());
                        UserRepository userRepo = new UserRepository(this);
                        userRepo.getUserById(sessionManager.getUserId());
                        td.teladoum.baobab.firebase.FirebaseHelper.getInstance().subscribeToFcmTopics();
                        com.google.firebase.messaging.FirebaseMessaging.getInstance().getToken()
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful() && task.getResult() != null) {
                                        td.teladoum.baobab.firebase.FirebaseHelper.getInstance().syncFcmToken(sessionManager.getUserId(), task.getResult());
                                    }
                                });
                    }
                } catch (Exception ignored) {}
            }).start();
        } catch (Exception ignored) {}
    }
}
