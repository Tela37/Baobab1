package td.teladoum.baobab.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.core.app.RemoteInput;

import td.teladoum.baobab.repositories.MessageRepository;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Récepteur pour gérer la réponse directe aux notifications de chat (style WhatsApp).
 */
public class DirectReplyReceiver extends BroadcastReceiver {
    public static final String KEY_TEXT_REPLY = "key_text_reply";

    @Override
    public void onReceive(Context context, Intent intent) {
        Bundle remoteInput = RemoteInput.getResultsFromIntent(intent);
        if (remoteInput != null) {
            CharSequence replyText = remoteInput.getCharSequence(KEY_TEXT_REPLY);
            if (replyText != null && !replyText.toString().trim().isEmpty()) {
                int conversationId = intent.getIntExtra("conversation_id", -1);
                SessionManager sessionManager = new SessionManager(context);
                int currentUserId = sessionManager.getUserId();

                if (conversationId != -1 && currentUserId > 0) {
                    MessageRepository messageRepository = new MessageRepository(context);
                    messageRepository.sendMessage(conversationId, currentUserId, replyText.toString().trim());
                }
            }
        }
    }
}
