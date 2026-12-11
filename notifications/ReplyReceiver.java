package td.teladoum.baobab.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.RemoteInput;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import td.teladoum.baobab.models.Message;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.TimeUtils;

public class ReplyReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        Bundle results = RemoteInput.getResultsFromIntent(intent);
        if (results == null) return;

        CharSequence replySeq = results.getCharSequence("key_reply");
        if (replySeq == null || TextUtils.isEmpty(replySeq)) return;
        String reply = replySeq.toString();

        String conversationId = intent.getStringExtra("conversationId");
        int notificationId = intent.getIntExtra("notification_id", -1);

        SessionManager sessionManager = new SessionManager(context);
        int currentUserId = sessionManager.getUserId();

        if (conversationId != null && currentUserId > 0) {
            DatabaseReference ref = FirebaseDatabase.getInstance()
                    .getReference("messages")
                    .child(conversationId);

            long messageId = System.currentTimeMillis();

            Message message = new Message(
                    (int) messageId,
                    Integer.parseInt(conversationId),
                    currentUserId,
                    reply,
                    null,
                    TimeUtils.getCurrentLocalDateTime(),
                    false,
                    true,
                    null,
                    null,
                    null,
                    false
            );

            ref.child(String.valueOf(messageId)).setValue(message);
        }

        if (notificationId != -1) {
            try {
                NotificationManagerCompat.from(context).cancel(notificationId);
            } catch (Exception ignored) {}
        }
    }
}
