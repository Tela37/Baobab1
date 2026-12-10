package td.teladoum.baobab.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.zegocloud.uikit.prebuilt.call.ZegoUIKitPrebuiltCallConfig;
import com.zegocloud.uikit.prebuilt.call.ZegoUIKitPrebuiltCallFragment;

import td.teladoum.baobab.R;
import td.teladoum.baobab.utils.SessionManager;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - CallActivity]
 * Cette activité gère les appels vocaux et vidéo en temps réel via l'SDK ZegoCloud.
 * Elle configure et intègre le fragment d'appel ZegoUIKitPrebuiltCallFragment.
 */
public class CallActivity extends AppCompatActivity {

    /**
     * [CYCLE DE VIE - onCreate]
     * Initialise la vue de l'appel et déclenche l'ajout du fragment d'appel ZegoCloud.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_call);

        addCallFragment();
    }

    /**
     * Configure et injecte le fragment d'appel ZegoCloud (audio ou vidéo, individuel ou de groupe)
     * en récupérant les identifiants de l'utilisateur courant et l'ID de l'appel depuis l'Intent.
     */
    public void addCallFragment() {
        // Identifiants de l'API ZegoCloud (AppID et AppSign)
        long appID = 384411590L;
        String appSign = "340379f0d83fde2c97552b9fa9cc9f786d1620b53820af62badc99055fd71c67";

        // Récupération de l'utilisateur connecté via SessionManager
        SessionManager sessionManager = new SessionManager(this);
        String currentUserId = String.valueOf(sessionManager.getUserId());
        String currentUserName = sessionManager.getName() != null && !sessionManager.getName().isEmpty() ? sessionManager.getName() : "User " + currentUserId;

        // Récupération des paramètres de l'appel depuis l'Intent (ID, cible, type vidéo/vocal, groupe)
        String callID = getIntent().getStringExtra("call_id");
        int targetId = getIntent().getIntExtra("target_id", getIntent().getIntExtra("receiver_id", 0));
        boolean isVideoCall = getIntent().getBooleanExtra("is_video_call", true);
        boolean isGroupCall = getIntent().getBooleanExtra("is_group_call", callID != null && callID.startsWith("group_call_"));

        // Génération de l'ID d'appel unique si non fourni
        if (callID == null || callID.isEmpty()) {
            if (targetId != 0 && sessionManager.getUserId() != -1) {
                callID = "call_" + Math.min(sessionManager.getUserId(), targetId) + "_" + Math.max(sessionManager.getUserId(), targetId);
            } else {
                callID = "call_" + System.currentTimeMillis();
            }
        }

        // Configuration du type d'appel (Groupe vs 1-à-1, Vidéo vs Vocal)
        ZegoUIKitPrebuiltCallConfig config;
        if (isGroupCall) {
            config = isVideoCall ? ZegoUIKitPrebuiltCallConfig.groupVideoCall() : ZegoUIKitPrebuiltCallConfig.groupVoiceCall();
        } else {
            config = isVideoCall ? ZegoUIKitPrebuiltCallConfig.oneOnOneVideoCall() : ZegoUIKitPrebuiltCallConfig.oneOnOneVoiceCall();
        }

        // Création du fragment ZegoCloud préconstruit
        ZegoUIKitPrebuiltCallFragment fragment = ZegoUIKitPrebuiltCallFragment.newInstance(
                appID, appSign, currentUserId, currentUserName, callID, config);

        // Insertion dynamique du fragment dans le conteneur de l'activité
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commitNow();
    }
}
