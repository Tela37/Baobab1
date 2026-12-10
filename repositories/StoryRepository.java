package td.teladoum.baobab.repositories;

import android.content.Context;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.Story;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.models.UserStoryGroup;
import td.teladoum.baobab.utils.TimeUtils;

/**
 * Repository 100% Cloud-Native (Firebase Realtime Database), sans stockage local Room/SQLite.
 */
public class StoryRepository {

    private final Map<Integer, Story> storiesCache = new ConcurrentHashMap<>();
    private final Map<Integer, Set<Integer>> storyViewsMap = new ConcurrentHashMap<>();
    private com.google.firebase.database.ValueEventListener liveStoriesListener;
    private final Context context;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public StoryRepository(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.notificationRepository = new NotificationRepository(context);
        this.userRepository = new UserRepository(context);
    }

    public boolean createStory(int userId, String imagePath, String caption) {
        return createStory(userId, imagePath, caption, null, null);
    }

    public boolean createStory(int userId, String imagePath, String caption, String musicTitle, String musicUrl) {
        int id = Math.abs((userId + "_" + System.currentTimeMillis()).hashCode());
        String createdAt = TimeUtils.getCurrentLocalDateTime();

        User user = userRepository.getUserById(userId);
        String userName = (user != null && user.getName() != null && !user.getName().trim().isEmpty()) ? user.getName() : "Utilisateur";
        String userAvatar = user != null ? user.getProfileImage() : null;

        Story story = new Story(id, userId, userName, userAvatar, imagePath, caption != null ? caption.trim() : "", createdAt);
        story.setMusicTitle(musicTitle);
        story.setMusicUrl(musicUrl);
        storiesCache.put(id, story);

        // Sync to Firebase Realtime Database exclusively
        FirebaseHelper.getInstance().syncStoryToRealtimeDb(story);

        return true;
    }

    public void loadStoriesFromCloud(Runnable onComplete) {
        FriendRepository.syncFriendDataFromCloud(onComplete);
        if (liveStoriesListener == null) {
            liveStoriesListener = new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                    if (snapshot.exists() && snapshot.hasChildren()) {
                        for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                            Story story = snap.getValue(Story.class);
                            if (story != null) {
                                storiesCache.put(story.getId(), story);
                                syncStoryViewsFromCloud(story.getId());
                            }
                        }
                    }
                    if (onComplete != null) {
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
                    }
                }

                @Override
                public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                    if (onComplete != null) {
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
                    }
                }
            };
            FirebaseHelper.getInstance().getRealtimeDb().getReference("stories")
                    .addValueEventListener(liveStoriesListener);
        } else {
            if (onComplete != null) {
                onComplete.run();
            }
        }
    }

    private void syncStoryViewsFromCloud(int storyId) {
        try {
            FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("story_views")
                    .child(String.valueOf(storyId))
                    .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                        @Override
                        public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                            Set<Integer> viewers = storyViewsMap.computeIfAbsent(storyId, k -> java.util.Collections.synchronizedSet(new HashSet<>()));
                            for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                                try {
                                    String key = snap.getKey();
                                    if (key != null) {
                                        int viewerId = Integer.parseInt(key);
                                        viewers.add(viewerId);
                                    }
                                } catch (Exception ignored) {}
                            }
                        }

                        @Override
                        public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {}
                    });
        } catch (Exception ignored) {}
    }

    public void loadStoriesPage(int limit, Runnable onComplete) {
        FirebaseHelper.getInstance().getRealtimeDb().getReference("stories")
                .orderByKey()
                .limitToLast(limit)
                .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                        for (com.google.firebase.database.DataSnapshot snap : snapshot.getChildren()) {
                            try {
                                Story story = snap.getValue(Story.class);
                                if (story != null) {
                                    storiesCache.put(story.getId(), story);
                                }
                            } catch (Exception ignored) {}
                        }
                        if (onComplete != null) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
                        }
                    }

                    @Override
                    public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                        if (onComplete != null) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
                        }
                    }
                });
    }

    public List<Story> getRecentStories() {
        List<Story> recent = new ArrayList<>();
        for (Story story : storiesCache.values()) {
            if (story != null) {
                if (TimeUtils.isWithinHours(story.getCreatedAt(), 24)) {
                    recent.add(story);
                }
            }
        }
        return recent;
    }

    public List<UserStoryGroup> getGroupedRecentStories() {
        List<Story> allStories = getRecentStories();
        List<UserStoryGroup> groups = new ArrayList<>();

        for (Story story : allStories) {
            User user = userRepository.getUserById(story.getUserId());
            if (user != null) {
                if (user.getProfileImage() != null && !user.getProfileImage().trim().isEmpty()) {
                    story.setUserAvatar(user.getProfileImage());
                }
                if (user.getName() != null && !user.getName().trim().isEmpty()) {
                    story.setUserName(user.getName());
                }
            }

            UserStoryGroup existingGroup = null;
            for (UserStoryGroup group : groups) {
                if (group.getUserId() == story.getUserId()) {
                    existingGroup = group;
                    break;
                }
            }

            if (existingGroup != null) {
                existingGroup.getStories().add(story);
            } else {
                List<Story> userStories = new ArrayList<>();
                userStories.add(story);
                UserStoryGroup newGroup = new UserStoryGroup(
                        story.getUserId(),
                        story.getUserName(),
                        story.getUserAvatar(),
                        userStories
                );
                groups.add(newGroup);
            }
        }

        return groups;
    }

    public boolean setStoryReaction(int storyId, int userId, String reactionType) {
        FirebaseHelper.getInstance().syncStoryReactionToRealtimeDb(storyId, userId, reactionType);
        return true;
    }

    public String getStoryReaction(int storyId, int userId) {
        return null;
    }

    public void recordStoryView(int storyId, int userId) {
        Story story = storiesCache.get(storyId);
        if (story != null && story.getUserId() == userId) {
            return;
        }

        Set<Integer> viewers = storyViewsMap.computeIfAbsent(storyId, k -> java.util.Collections.synchronizedSet(new HashSet<>()));
        viewers.add(userId);

        try {
            FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("story_views")
                    .child(String.valueOf(storyId))
                    .child(String.valueOf(userId))
                    .setValue(true);
        } catch (Exception ignored) {}
    }

    public int getStoryViewsCount(int storyId) {
        Set<Integer> viewers = storyViewsMap.get(storyId);
        return viewers != null ? viewers.size() : 0;
    }

    public boolean addStoryComment(int storyId, int userId, String comment) {
        if (comment == null || comment.trim().isEmpty()) return false;
        FirebaseHelper.getInstance().syncStoryCommentToRealtimeDb(storyId, userId, comment.trim());
        return true;
    }

    public List<UserStoryGroup> getGroupedRecentStories(int currentUserId) {
        List<UserStoryGroup> allGroups = getGroupedRecentStories();
        List<UserStoryGroup> filteredGroups = new ArrayList<>();
        FriendRepository friendRepo = new FriendRepository(context);
        List<User> friends = friendRepo.getFriendsList(currentUserId, null);
        boolean hasFriends = (friends != null && !friends.isEmpty());

        for (UserStoryGroup group : allGroups) {
            if (group.getUserId() == currentUserId) {
                filteredGroups.add(group);
            } else if (!hasFriends || friendRepo.isFriend(currentUserId, group.getUserId())) {
                filteredGroups.add(group);
            }
        }
        return filteredGroups;
    }

    public List<User> getStoryViewers(int storyId, UserRepository userRepository) {
        List<User> viewersList = new ArrayList<>();
        Set<Integer> viewerIds = storyViewsMap.get(storyId);
        if (viewerIds != null && userRepository != null) {
            for (int uId : viewerIds) {
                User u = userRepository.getUserById(uId);
                if (u != null) viewersList.add(u);
            }
        }
        return viewersList;
    }

    public void getStoryCommentsFromCloud(int storyId, java.util.function.Consumer<List<td.teladoum.baobab.models.StoryCommentItem>> callback) {
        try {
            FirebaseHelper.getInstance().getRealtimeDb()
                    .getReference("story_comments")
                    .child(String.valueOf(storyId))
                    .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                        @Override
                        public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot snapshot) {
                            List<td.teladoum.baobab.models.StoryCommentItem> comments = new ArrayList<>();
                            for (com.google.firebase.database.DataSnapshot userSnap : snapshot.getChildren()) {
                                for (com.google.firebase.database.DataSnapshot commentSnap : userSnap.getChildren()) {
                                    String text = commentSnap.getValue(String.class);
                                    if (text != null) {
                                        td.teladoum.baobab.models.StoryCommentItem item = new td.teladoum.baobab.models.StoryCommentItem();
                                        item.comment = text;
                                        item.userId = 0;
                                        item.userName = "Utilisateur";
                                        comments.add(item);
                                    }
                                }
                            }
                            if (callback != null) callback.accept(comments);
                        }

                        @Override
                        public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {
                            if (callback != null) callback.accept(new ArrayList<>());
                        }
                    });
        } catch (Exception e) {
            if (callback != null) callback.accept(new ArrayList<>());
        }
    }
}
