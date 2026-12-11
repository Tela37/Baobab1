package td.teladoum.baobab.notifications;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import td.teladoum.baobab.R;
import td.teladoum.baobab.activities.AcceuilActivity;
import td.teladoum.baobab.activities.AmiActivity;
import td.teladoum.baobab.activities.CallActivity;
import td.teladoum.baobab.activities.ChatActivity;
import td.teladoum.baobab.activities.NotificationActivity;

public class NotificationHelper {

    public static final String CHANNEL_ID = "chat_messages_channel";
    public static final String CHANNEL_NAME = "Notifications BaobabTD";
    private static final int BADGE_NOTIF_ID = 99991;

    public static void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Notifications et messages BaobabTD");
            channel.setShowBadge(true);

            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static void updateAppBadge(Context context, int totalUnreadCount) {
        if (context == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);

        if (totalUnreadCount <= 0) {
            try {
                manager.cancel(BADGE_NOTIF_ID);
            } catch (Exception ignored) {}
            return;
        }

        Intent intent = new Intent(context, AcceuilActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.chaticon)
                .setContentTitle("Baobab TD")
                .setContentText(totalUnreadCount + " élément(s) non lu(s)")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setNumber(totalUnreadCount)
                .setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            manager.notify(BADGE_NOTIF_ID, builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showChatNotification(Context context,
                                          String title,
                                          String body,
                                          int conversationId,
                                          String receiverName) {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);

        Intent intent = new Intent(context, ChatActivity.class);
        intent.putExtra("conversation_id", conversationId);
        intent.putExtra("receiver_name", receiverName);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                conversationId != 0 ? conversationId : (int) System.currentTimeMillis(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        androidx.core.app.Person sender = new androidx.core.app.Person.Builder()
                .setName(receiverName != null && !receiverName.isEmpty() ? receiverName : title)
                .build();

        NotificationCompat.MessagingStyle messagingStyle = new NotificationCompat.MessagingStyle(sender)
                .addMessage(body, System.currentTimeMillis(), sender);

        String KEY_REPLY = "key_reply";
        androidx.core.app.RemoteInput remoteInput = new androidx.core.app.RemoteInput.Builder(KEY_REPLY)
                .setLabel("Répondre")
                .build();

        int notifId = (int) System.currentTimeMillis();

        // 1. Réponse rapide
        Intent replyIntent = new Intent(context, ReplyReceiver.class);
        replyIntent.putExtra("conversationId", String.valueOf(conversationId));
        replyIntent.putExtra("notification_id", notifId);

        PendingIntent replyPendingIntent = PendingIntent.getBroadcast(
                context,
                conversationId != 0 ? conversationId : notifId,
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE
        );

        NotificationCompat.Action replyAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                "Répondre",
                replyPendingIntent
        )
        .addRemoteInput(remoteInput)
        .build();

        // 2. Marquer comme lu ✅
        Intent readIntent = new Intent(context, MarkReadReceiver.class);
        readIntent.putExtra("conversationId", String.valueOf(conversationId));
        readIntent.putExtra("notification_id", notifId);

        PendingIntent readPendingIntent = PendingIntent.getBroadcast(
                context,
                conversationId != 0 ? conversationId + 1000 : notifId + 1000,
                readIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Action markReadAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_agenda,
                "Lu",
                readPendingIntent
        ).build();

        // 3. J'aime 👍
        Intent likeIntent = new Intent(context, LikeReceiver.class);
        likeIntent.putExtra("postId", String.valueOf(conversationId));
        likeIntent.putExtra("notification_id", notifId);

        PendingIntent likePendingIntent = PendingIntent.getBroadcast(
                context,
                conversationId != 0 ? conversationId + 2000 : notifId + 2000,
                likeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Action likeAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_today,
                "👍 J'aime",
                likePendingIntent
        ).build();

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.chaticon)
                .setStyle(messagingStyle)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .addAction(replyAction)
                .addAction(markReadAction)
                .addAction(likeAction)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify(notifId, builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showFriendRequestNotification(Context context, String title, String body) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);

        Intent intent = new Intent(context, AmiActivity.class);
        intent.putExtra("open_requests", true);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                999,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.BigTextStyle bigTextStyle = new NotificationCompat.BigTextStyle()
                .bigText(body);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_nav_friends)
                .setStyle(bigTextStyle)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify((int) System.currentTimeMillis(), builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showGeneralNotification(Context context, String title, String body) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);

        Intent intent = new Intent(context, NotificationActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                888,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.BigTextStyle bigTextStyle = new NotificationCompat.BigTextStyle()
                .bigText(body);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notifications)
                .setStyle(bigTextStyle)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify((int) System.currentTimeMillis(), builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showIncomingCallNotification(Context context,
                                                  String callerName,
                                                  String targetUserId,
                                                  String callId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        createNotificationChannel(context);
        int notifId = (int) System.currentTimeMillis();

        Intent acceptIntent = new Intent(context, CallActivity.class);
        acceptIntent.putExtra("call_id", callId);
        acceptIntent.putExtra("target_id", targetUserId != null ? Integer.parseInt(targetUserId) : 0);
        acceptIntent.putExtra("is_video_call", false);
        acceptIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent acceptPendingIntent = PendingIntent.getActivity(
                context,
                notifId + 1,
                acceptIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent declineIntent = new Intent(context, DeclineCallReceiver.class);
        declineIntent.putExtra("targetUserId", targetUserId);
        declineIntent.putExtra("notification_id", notifId);

        PendingIntent declinePendingIntent = PendingIntent.getBroadcast(
                context,
                notifId + 2,
                declineIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Action declineAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Refuser",
                declinePendingIntent
        ).build();

        Intent callbackIntent = new Intent(context, CallbackReceiver.class);
        callbackIntent.putExtra("targetUserId", targetUserId);
        callbackIntent.putExtra("notification_id", notifId);

        PendingIntent callbackPendingIntent = PendingIntent.getBroadcast(
                context,
                notifId + 3,
                callbackIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Action callbackAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_call,
                "Rappeler",
                callbackPendingIntent
        ).build();

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.chaticon)
                .setContentTitle("Appel entrant")
                .setContentText("📞 " + (callerName != null ? callerName : "Tela Doum"))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(acceptPendingIntent)
                .addAction(declineAction)
                .addAction(callbackAction);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify(notifId, builder.build());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showNotification(Context context,
                                        String title,
                                        String body,
                                        int conversationId,
                                        String receiverName) {
        showChatNotification(context, title, body, conversationId, receiverName);
    }
}
