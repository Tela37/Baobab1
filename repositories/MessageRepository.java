package td.teladoum.baobab.repositories;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.Message;
import td.teladoum.baobab.utils.SessionManager;
import td.teladoum.baobab.utils.TimeUtils;


/**
 * Repository Cloud-Native pour la gestion des messages exclusivement via Realtime Database avec mise en cache locale.
 */
public class MessageRepository {

    private static final Map<Integer, List<Message>> messageCache = new ConcurrentHashMap<>();
    private final Context context;

    private static final String PREF_OFFLINE_MESSAGES = "baobab_offline_messages_pref";
    private static final String KEY_OFFLINE_MESSAGES_JSON = "offline_messages_json";

    private static final String PREF_CACHED_MESSAGES = "baobab_cached_messages_pref";
    private static final String KEY_CACHED_MESSAGES_MAP_JSON = "cached_messages_map_json";

    public MessageRepository(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
        if (this.context != null) {
            loadAllCachedMessages(this.context);
        }
    }

    public MessageRepository(Object unused) {
        this.context = null;
    }

    public static void saveCachedMessages(Context context) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_CACHED_MESSAGES, Context.MODE_PRIVATE);
            JSONObject mapObj = new JSONObject();
            for (Map.Entry<Integer, List<Message>> entry : messageCache.entrySet()) {
                JSONArray array = new JSONArray();
                List<Message> list = entry.getValue();
                if (list != null) {
                    synchronized (list) {
                        for (Message m : list) {
                            JSONObject obj = messageToJson(m);
                            if (obj != null) {
                                array.put(obj);
                            }
                        }
                    }
                }
                mapObj.put(String.valueOf(entry.getKey()), array);
            }
            prefs.edit().putString(KEY_CACHED_MESSAGES_MAP_JSON, mapObj.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static void loadAllCachedMessages(Context context) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_CACHED_MESSAGES, Context.MODE_PRIVATE);
            String jsonStr = prefs.getString(KEY_CACHED_MESSAGES_MAP_JSON, "{}");
            JSONObject mapObj = new JSONObject(jsonStr);
            java.util.Iterator<String> keys = mapObj.keys();
            while (keys.hasNext()) {
                String convIdStr = keys.next();
                try {
                    int convId = Integer.parseInt(convIdStr);
                    JSONArray array = mapObj.getJSONArray(convIdStr);
                    List<Message> list = Collections.synchronizedList(new ArrayList<>());
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject obj = array.getJSONObject(i);
                        Message m = jsonToMessage(obj);
                        if (m != null) {
                            list.add(m);
                        }
                    }
                    sortMessagesChronologically(list);
                    messageCache.put(convId, list);
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
    }

    public static boolean isNetworkAvailable(Context context) {
        if (context == null) return true;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
                return activeNetwork != null && activeNetwork.isConnected();
            }
        } catch (Exception e) {
            // ignore
        }
        return true;
    }

    public boolean sendMessage(int conversationId, int senderId, String message) {
        return sendMessage(conversationId, senderId, message, null, null, null);
    }

    public boolean sendMessage(int conversationId, int senderId, String message, String imagePath) {
        return sendMessage(conversationId, senderId, message, imagePath, null, null);
    }

    public boolean sendMessage(
            int conversationId,
            int senderId,
            String message,
            String imagePath,
            Integer replyToMessageId,
            String replyToText) {

        boolean hasText = message != null && !message.trim().isEmpty();
        boolean hasImage = imagePath != null && !imagePath.trim().isEmpty();

        if (!hasText && !hasImage) {
            return false;
        }

        int msgId = (int) (Math.abs((long) (conversationId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        Message msg = new Message(
                msgId,
                conversationId,
                senderId,
                hasText ? message.trim() : "",
                imagePath,
                createdAt,
                false,
                true,
                replyToMessageId,
                replyToText,
                null,
                false
        );

        List<Message> list = messageCache.computeIfAbsent(conversationId, k -> Collections.synchronizedList(new ArrayList<>()));
        list.add(msg);
        saveMessagesToRoom(context, list);
        saveCachedMessages(context);

        if (isNetworkAvailable(context)) {
            try {
                FirebaseHelper.getInstance().syncMessageToRealtimeDb(conversationId, msg);
            } catch (Exception e) {
                saveOfflineMessage(context, msg);
            }
        } else {
            saveOfflineMessage(context, msg);
        }

        return true;
    }

    public boolean sendCallMessage(int conversationId, int senderId, String callType, String callStatus, long durationSeconds) {
        int msgId = (int) (Math.abs((long) (conversationId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        Message msg = new Message(msgId, conversationId, senderId, "", createdAt);
        msg.setCallMessage(true);
        msg.setVideoCall("VIDEO".equalsIgnoreCase(callType));
        msg.setCallStatus(callStatus);
        msg.setCallDurationSeconds((int) durationSeconds);

        List<Message> list = messageCache.computeIfAbsent(conversationId, k -> Collections.synchronizedList(new ArrayList<>()));
        list.add(msg);
        sortMessagesChronologically(list);
        saveMessagesToRoom(context, list);
        saveCachedMessages(context);

        if (isNetworkAvailable(context)) {
            try {
                FirebaseHelper.getInstance().syncMessageToRealtimeDb(conversationId, msg);
            } catch (Exception ignored) {}
        }
        return true;
    }

    public boolean sendVideoMessage(int conversationId, int senderId, String videoPath) {
        return sendVideoMessage(conversationId, senderId, videoPath, null, null);
    }

    public boolean sendVideoMessage(int conversationId, int senderId, String videoPath, Integer replyToMessageId, String replyToText) {
        if (videoPath == null || videoPath.trim().isEmpty()) return false;
        int msgId = (int) (Math.abs((long) (conversationId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        Message msg = new Message(msgId, conversationId, senderId, "", createdAt);
        msg.setVideoPath(videoPath);
        msg.setReplyToMessageId(replyToMessageId);
        msg.setReplyToText(replyToText);

        List<Message> list = messageCache.computeIfAbsent(conversationId, k -> Collections.synchronizedList(new ArrayList<>()));
        list.add(msg);
        saveMessagesToRoom(context, list);
        saveCachedMessages(context);

        if (isNetworkAvailable(context)) {
            try {
                FirebaseHelper.getInstance().syncMessageToRealtimeDb(conversationId, msg);
            } catch (Exception e) {
                saveOfflineMessage(context, msg);
            }
        } else {
            saveOfflineMessage(context, msg);
        }

        return true;
    }

    public boolean sendAudioMessage(int conversationId, int senderId, String audioPath) {
        return sendAudioMessage(conversationId, senderId, audioPath, null, null, null);
    }

    public boolean sendAudioMessage(int conversationId, int senderId, String audioPath, Integer replyToMessageId, String replyToText) {
        return sendAudioMessage(conversationId, senderId, audioPath, replyToMessageId, replyToText, null);
    }

    public boolean sendAudioMessage(int conversationId, int senderId, String audioPath, Integer replyToMessageId, String replyToText, List<Integer> waveform) {
        if (audioPath == null || audioPath.trim().isEmpty()) return false;
        int msgId = (int) (Math.abs((long) (conversationId + "_" + senderId + "_" + System.currentTimeMillis() + "_" + System.nanoTime()).hashCode()) % Integer.MAX_VALUE) + 1;
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        Message msg = new Message(msgId, conversationId, senderId, "", createdAt);
        msg.setAudioPath(audioPath);
        msg.setReplyToMessageId(replyToMessageId);
        msg.setReplyToText(replyToText);
        msg.setWaveform(waveform);

        List<Message> list = messageCache.computeIfAbsent(conversationId, k -> Collections.synchronizedList(new ArrayList<>()));
        list.add(msg);
        saveMessagesToRoom(context, list);
        saveCachedMessages(context);

        if (isNetworkAvailable(context)) {
            try {
                FirebaseHelper.getInstance().syncMessageToRealtimeDb(conversationId, msg);
            } catch (Exception e) {
                saveOfflineMessage(context, msg);
            }
        } else {
            saveOfflineMessage(context, msg);
        }

        return true;
    }

    public static void saveOfflineMessage(Context context, Message msg) {
        if (context == null || msg == null) return;
        try {
            List<Message> list = getOfflinePendingMessages(context);
            list.add(msg);
            saveAllOfflineMessages(context, list);
        } catch (Exception ignored) {}
    }

    public static List<Message> getOfflinePendingMessages(Context context) {
        List<Message> list = new ArrayList<>();
        if (context == null) return list;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_OFFLINE_MESSAGES, Context.MODE_PRIVATE);
            String jsonStr = prefs.getString(KEY_OFFLINE_MESSAGES_JSON, "[]");
            JSONArray array = new JSONArray(jsonStr);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                Message m = jsonToMessage(obj);
                if (m != null) {
                    list.add(m);
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static void saveAllOfflineMessages(Context context, List<Message> messages) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_OFFLINE_MESSAGES, Context.MODE_PRIVATE);
            JSONArray array = new JSONArray();
            if (messages != null) {
                for (Message m : messages) {
                    JSONObject obj = messageToJson(m);
                    if (obj != null) {
                        array.put(obj);
                    }
                }
            }
            prefs.edit().putString(KEY_OFFLINE_MESSAGES_JSON, array.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static int syncPendingMessages(Context context) {
        if (context == null || !isNetworkAvailable(context)) return 0;
        List<Message> pending = getOfflinePendingMessages(context);
        if (pending.isEmpty()) return 0;

        int syncedCount = 0;
        List<Message> remaining = new ArrayList<>();
        for (Message msg : pending) {
            try {
                FirebaseHelper.getInstance().syncMessageToRealtimeDb(msg.getConversationId(), msg);

                List<Message> list = messageCache.computeIfAbsent(msg.getConversationId(), k -> Collections.synchronizedList(new ArrayList<>()));
                if (!list.contains(msg)) {
                    list.add(msg);
                }
                syncedCount++;
            } catch (Exception e) {
                remaining.add(msg);
            }
        }
        saveAllOfflineMessages(context, remaining);
        saveCachedMessages(context);
        return syncedCount;
    }

    private static JSONObject messageToJson(Message m) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("id", m.getId());
            obj.put("conversationId", m.getConversationId());
            obj.put("senderId", m.getSenderId());
            obj.put("message", m.getMessage());
            obj.put("imagePath", m.getImagePath());
            obj.put("videoPath", m.getVideoPath());
            obj.put("audioPath", m.getAudioPath());
            obj.put("createdAt", m.getCreatedAt());
            obj.put("isRead", m.isRead());
            obj.put("isDelivered", m.isDelivered());
            obj.put("isDeleted", m.isDeleted());
            if (m.getReplyToMessageId() != null) {
                obj.put("replyToMessageId", m.getReplyToMessageId());
            }
            obj.put("replyToText", m.getReplyToText());
            obj.put("reaction", m.getReaction());
            if (m.getWaveform() != null && !m.getWaveform().isEmpty()) {
                JSONArray wfArray = new JSONArray();
                for (Integer amp : m.getWaveform()) {
                    wfArray.put(amp);
                }
                obj.put("waveform", wfArray);
            }
            return obj;
        } catch (Exception e) {
            return null;
        }
    }

    private static Message jsonToMessage(JSONObject obj) {
        try {
            Message m = new Message();
            m.setId(obj.optInt("id"));
            m.setConversationId(obj.optInt("conversationId"));
            m.setSenderId(obj.optInt("senderId"));
            m.setMessage(obj.optString("message", ""));
            m.setImagePath(obj.optString("imagePath", null));
            m.setVideoPath(obj.optString("videoPath", null));
            m.setAudioPath(obj.optString("audioPath", null));
            m.setCreatedAt(obj.optString("createdAt", ""));
            m.setRead(obj.optBoolean("isRead", false));
            m.setDelivered(obj.optBoolean("isDelivered", false));
            m.setDeleted(obj.optBoolean("isDeleted", false));
            if (obj.has("replyToMessageId") && !obj.isNull("replyToMessageId")) {
                m.setReplyToMessageId(obj.getInt("replyToMessageId"));
            }
            m.setReplyToText(obj.optString("replyToText", null));
            m.setReaction(obj.optString("reaction", null));
            if (obj.has("waveform") && !obj.isNull("waveform")) {
                JSONArray wfArray = obj.getJSONArray("waveform");
                List<Integer> wfList = new ArrayList<>();
                for (int i = 0; i < wfArray.length(); i++) {
                    wfList.add(wfArray.getInt(i));
                }
                m.setWaveform(wfList);
            }
            return m;
        } catch (Exception e) {
            return null;
        }
    }

    private static final Map<Integer, com.google.firebase.database.ValueEventListener> messageListenersMap = new ConcurrentHashMap<>();

    public static void sortMessagesChronologically(List<Message> messages) {
        if (messages == null || messages.size() < 2) return;
        synchronized (messages) {
            messages.sort((m1, m2) -> {
                String t1 = m1 != null && m1.getCreatedAt() != null ? m1.getCreatedAt() : "";
                String t2 = m2 != null && m2.getCreatedAt() != null ? m2.getCreatedAt() : "";
                int cmp = t1.compareTo(t2);
                if (cmp != 0) return cmp;
                int id1 = m1 != null ? m1.getId() : 0;
                int id2 = m2 != null ? m2.getId() : 0;
                return Integer.compare(id1, id2);
            });
        }
    }

    private static final Map<Integer, String> oldestMessageKeysMap = new ConcurrentHashMap<>();

    public void loadMessagesPage(int conversationId, int limit, Runnable onComplete) {
        if (conversationId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }

        com.google.firebase.database.DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("messages")
                .child(String.valueOf(conversationId));

        String oldestKey = oldestMessageKeysMap.get(conversationId);
        com.google.firebase.database.Query query;
        if (oldestKey == null) {
            query = ref.orderByKey().limitToLast(limit);
        } else {
            query = ref.orderByKey().endBefore(oldestKey).limitToLast(limit);
        }

        query.addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                List<Message> pageMessages = new ArrayList<>();
                String firstKeyInBatch = null;

                for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                    if (firstKeyInBatch == null) {
                        firstKeyInBatch = snap.getKey();
                    }
                    Message msg = snap.getValue(Message.class);
                    if (msg != null) {
                        pageMessages.add(msg);
                    }
                }

                if (firstKeyInBatch != null) {
                    oldestMessageKeysMap.put(conversationId, firstKeyInBatch);
                }

                List<Message> existing = messageCache.computeIfAbsent(conversationId, k -> Collections.synchronizedList(new ArrayList<>()));
                synchronized (existing) {
                    for (Message m : pageMessages) {
                        boolean exists = false;
                        for (Message e : existing) {
                            if (e.getId() == m.getId()) {
                                exists = true;
                                break;
                            }
                        }
                        if (!exists) {
                            existing.add(m);
                        }
                    }
                    sortMessagesChronologically(existing);
                }
                saveMessagesToRoom(context, existing);
                saveCachedMessages(context);

                if (onComplete != null) {
                    onComplete.run();
                }
            }

            @Override
            public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                if (onComplete != null) {
                    onComplete.run();
                }
            }
        });
    }

    public void loadMessagesFromCloud(int conversationId, Runnable onComplete) {
        if (conversationId <= 0) {
            if (onComplete != null) onComplete.run();
            return;
        }

        com.google.firebase.database.DatabaseReference ref = FirebaseHelper.getInstance().getRealtimeDb()
                .getReference("messages")
                .child(String.valueOf(conversationId));

        if (!messageListenersMap.containsKey(conversationId)) {
            com.google.firebase.database.ValueEventListener listener = new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                    List<Message> existingList = messageCache.get(conversationId);
                    Map<Integer, Boolean> readStatusMap = new java.util.HashMap<>();
                    if (existingList != null) {
                        synchronized (existingList) {
                            for (Message m : existingList) {
                                if (m.isRead()) {
                                    readStatusMap.put(m.getId(), true);
                                }
                            }
                        }
                    }

                    List<Message> fetched = Collections.synchronizedList(new ArrayList<>());
                    for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                        Message msg = snap.getValue(Message.class);
                        if (msg != null) {
                            if (Boolean.TRUE.equals(readStatusMap.get(msg.getId()))) {
                                msg.setRead(true);
                            }
                            fetched.add(msg);
                        }
                    }
                    sortMessagesChronologically(fetched);
                    messageCache.put(conversationId, fetched);
                    saveMessagesToRoom(context, fetched);
                    saveCachedMessages(context);
                    if (onComplete != null) {
                        onComplete.run();
                    }
                }

                @Override
                public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                    if (onComplete != null) {
                        onComplete.run();
                    }
                }
            };
            messageListenersMap.put(conversationId, listener);
            ref.addValueEventListener(listener);
        } else {
            if (onComplete != null) {
                onComplete.run();
            }
        }
    }

    public static void saveMessagesToRoom(Context context, List<Message> messages) {
    }

    public List<Message> getMessages(int conversationId) {
        List<Message> list = messageCache.get(conversationId);
        if (list == null) return new ArrayList<>();
        synchronized (list) {
            List<Message> copy = new ArrayList<>(list);
            sortMessagesChronologically(copy);
            return copy;
        }
    }

    public boolean setMessageReaction(int messageId, int userId, String reaction) {
        for (List<Message> list : messageCache.values()) {
            synchronized (list) {
                for (Message msg : list) {
                    if (msg.getId() == messageId) {
                        msg.setReaction(reaction);
                        saveMessagesToRoom(context, list);
                        saveCachedMessages(context);
                        if (isNetworkAvailable(context)) {
                            FirebaseHelper.getInstance().syncMessageReactionToRealtimeDb(messageId, userId, reaction);
                        }
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public boolean setMessageReaction(int messageId, String reaction) {
        return setMessageReaction(messageId, 0, reaction);
    }

    public boolean deleteMessage(int messageId) {
        for (List<Message> list : messageCache.values()) {
            synchronized (list) {
                for (Message msg : list) {
                    if (msg.getId() == messageId) {
                        if (!TimeUtils.isWithinHours(msg.getCreatedAt(), 10)) {
                            return false;
                        }
                        msg.setDeleted(true);
                        msg.setMessage("Ce message a été supprimé 🚫");
                        msg.setImagePath(null);
                        msg.setVideoPath(null);
                        msg.setAudioPath(null);
                        saveCachedMessages(context);
                        if (isNetworkAvailable(context)) {
                            FirebaseHelper.getInstance().syncMessageToRealtimeDb(msg.getConversationId(), msg);
                        }
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public void markMessagesAsRead(int conversationId, int currentUserId) {
        List<Message> list = messageCache.get(conversationId);
        if (list != null) {
            boolean changed = false;
            synchronized (list) {
                for (Message msg : list) {
                    if (msg.getSenderId() != currentUserId && !msg.isRead()) {
                        msg.setRead(true);
                        changed = true;
                        FirebaseHelper.getInstance().syncMessageToRealtimeDb(conversationId, msg);
                    }
                }
            }
            if (changed) {
                saveCachedMessages(context);
            }
        }
    }

    public String getLastMessage(int conversationId) {
        List<Message> list = messageCache.get(conversationId);
        if (list == null || list.isEmpty()) {
            list = getMessages(conversationId);
        }
        if (list == null || list.isEmpty()) return "Aucun message";
        synchronized (list) {
            Message last = list.get(list.size() - 1);
            if (last == null) return "Aucun message";
            if (last.isDeleted()) return "Ce message a été supprimé 🚫";
            if (last.isCallMessage()) {
                return last.isVideoCall() ? "Appel vidéo" : "Appel vocal";
            }
            String imgPath = last.getImagePath();
            if (imgPath != null && !imgPath.trim().isEmpty() && !imgPath.equalsIgnoreCase("null")) {
                int currentUserId = -1;
                if (context != null) {
                    SessionManager sessionManager = new SessionManager(context);
                    currentUserId = sessionManager.getUserId();
                }
                if (last.getSenderId() == currentUserId) {
                    return "Vous avez envoyé une image";
                } else {
                    return "Image reçue";
                }
            }
            String vidPath = last.getVideoPath();
            if (vidPath != null && !vidPath.trim().isEmpty() && !vidPath.equalsIgnoreCase("null")) {
                int currentUserId = -1;
                if (context != null) {
                    SessionManager sessionManager = new SessionManager(context);
                    currentUserId = sessionManager.getUserId();
                }
                if (last.getSenderId() == currentUserId) {
                    return "Vous avez envoyé une vidéo";
                } else {
                    return "Vidéo reçue";
                }
            }
            String audPath = last.getAudioPath();
            if (audPath != null && !audPath.trim().isEmpty() && !audPath.equalsIgnoreCase("null")) {
                int currentUserId = -1;
                if (context != null) {
                    SessionManager sessionManager = new SessionManager(context);
                    currentUserId = sessionManager.getUserId();
                }
                if (last.getSenderId() == currentUserId) {
                    return "Vous avez envoyé un message vocal";
                } else {
                    return "Vous avez un message vocal";
                }
            }
            String text = last.getMessage();
            if (text != null && !text.trim().isEmpty()) {
                return text;
            }
            return "Aucun message";
        }
    }

    public String getLastMessageTimestamp(int conversationId) {
        List<Message> list = messageCache.get(conversationId);
        if (list == null || list.isEmpty()) {
            list = getMessages(conversationId);
        }
        if (list == null || list.isEmpty()) return "";
        synchronized (list) {
            Message last = list.get(list.size() - 1);
            return last != null && last.getCreatedAt() != null ? last.getCreatedAt() : "";
        }
    }

    public int getLastMessageId(int conversationId) {
        List<Message> list = messageCache.get(conversationId);
        if (list == null || list.isEmpty()) {
            list = getMessages(conversationId);
        }
        if (list == null || list.isEmpty()) return -1;
        synchronized (list) {
            Message last = list.get(list.size() - 1);
            return last != null ? last.getId() : -1;
        }
    }

    public boolean clearConversationMessages(int conversationId) {
        messageCache.remove(conversationId);
        saveCachedMessages(context);
        return true;
    }

    public boolean updateMessage(int messageId, String newText) {
        if (newText == null || newText.trim().isEmpty()) return false;
        for (List<Message> list : messageCache.values()) {
            synchronized (list) {
                for (Message msg : list) {
                    if (msg.getId() == messageId) {
                        if (!TimeUtils.isWithinHours(msg.getCreatedAt(), 1)) {
                            return false;
                        }
                        msg.setMessage(newText.trim());
                        saveCachedMessages(context);
                        if (isNetworkAvailable(context)) {
                            FirebaseHelper.getInstance().syncMessageToRealtimeDb(msg.getConversationId(), msg);
                        }
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public int getUnreadCount(int conversationId, int currentUserId) {
        List<Message> list = messageCache.get(conversationId);
        if (list == null) return 0;
        int unread = 0;
        synchronized (list) {
            for (Message msg : list) {
                if (msg.getSenderId() != currentUserId && !msg.isRead() && !msg.isDeleted()) {
                    unread++;
                }
            }
        }
        return unread;
    }

    public static void clearCaches() {
        messageCache.clear();
        messageListenersMap.clear();
        oldestMessageKeysMap.clear();
    }
}
