package td.teladoum.baobab.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;

import androidx.core.app.RemoteInput;

import td.teladoum.baobab.repositories.MessageRepository;
import td.teladoum.baobab.utils.SessionManager;

public class NotificationReplyReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Bundle remoteInputResults = RemoteInput.getResultsFromIntent(intent);
        if (remoteInputResults != null) {
            CharSequence replyText = remoteInputResults.getCharSequence("key_text_reply");
            if (replyText != null && !TextUtils.isEmpty(replyText)) {
                int conversationId = intent.getIntExtra("conversation_id", -1);
                SessionManager sessionManager = new SessionManager(context);
                int currentUserId = sessionManager.getUserId();
                if (conversationId > 0 && currentUserId > 0) {
                    MessageRepository messageRepo = new MessageRepository(context);
                    messageRepo.sendMessage(conversationId, currentUserId, replyText.toString());
                }
            }
        }
    }
}
