package td.teladoum.baobab.adapters;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import td.teladoum.baobab.R;
import td.teladoum.baobab.activities.AcceuilActivity;
import td.teladoum.baobab.activities.CommenterActivity;
import td.teladoum.baobab.activities.UserPageActivity;
import td.teladoum.baobab.helpers.GeminiHelper;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.TimeUtils;

/**
 * Adaptateur RecyclerView pour l'affichage des publications (posts) sur le fil d'actualité.
 * Gère les photos, vidéos, textes, j'aime, réactions émojis (❤️, 😂, 👍, etc.), commentaires, partages,
 * l'édition/suppression pour l'auteur, le zoom d'image et la lecture vidéo.
 */
public class PostAdapter extends RecyclerView.Adapter<PostAdapter.PostViewHolder> {

    private final List<Post> postList;
    private final int currentUserId;
    private final OnPostClickListener listener;

    public interface OnPostClickListener {
        void onLikeClick(Post post);
        void onReactionClick(Post post, String reactionType);
        void onCommentClick(Post post);
        void onShareClick(Post post);
        void onReportClick(Post post);
        void onEditClick(Post post);
        void onDeleteClick(Post post);
        void onImageClick(String imagePath);
        void onImageClick(Post post);
        void onVideoClick(String videoPath);
    }

    public PostAdapter(List<Post> postList, int currentUserId, OnPostClickListener listener) {
        this.postList = postList;
        this.currentUserId = currentUserId;
        this.listener = listener;
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        if (postList != null && position >= 0 && position < postList.size()) {
            Post post = postList.get(position);
            return post != null ? post.getId() : position;
        }
        return position;
    }

    public void updatePosts(List<Post> newPosts) {
        if (newPosts == null) return;
        if (newPosts == this.postList) {
            notifyDataSetChanged();
            return;
        }
        androidx.recyclerview.widget.DiffUtil.DiffResult diffResult = androidx.recyclerview.widget.DiffUtil.calculateDiff(new PostDiffCallback(this.postList, newPosts));
        this.postList.clear();
        this.postList.addAll(newPosts);
        diffResult.dispatchUpdatesTo(this);
    }

    private static class PostDiffCallback extends androidx.recyclerview.widget.DiffUtil.Callback {
        private final List<Post> oldList;
        private final List<Post> newList;

        public PostDiffCallback(List<Post> oldList, List<Post> newList) {
            this.oldList = oldList;
            this.newList = newList;
        }

        @Override
        public int getOldListSize() {
            return oldList != null ? oldList.size() : 0;
        }

        @Override
        public int getNewListSize() {
            return newList != null ? newList.size() : 0;
        }

        @Override
        public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
            Post oldPost = oldList.get(oldItemPosition);
            Post newPost = newList.get(newItemPosition);
            return oldPost != null && newPost != null && oldPost.getId() == newPost.getId();
        }

        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            Post oldPost = oldList.get(oldItemPosition);
            Post newPost = newList.get(newItemPosition);
            if (oldPost == null || newPost == null) return false;

            return oldPost.getLikesCount() == newPost.getLikesCount()
                    && oldPost.isLikedByCurrentUser() == newPost.isLikedByCurrentUser()
                    && java.util.Objects.equals(oldPost.getContent(), newPost.getContent())
                    && java.util.Objects.equals(oldPost.getUserReactionType(), newPost.getUserReactionType());
        }
    }

    @NonNull
    @Override
    public PostViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_post, parent, false);
        return new PostViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PostViewHolder holder, int position) {
        Post post = postList.get(position);

        String displayName = (post.getAuthorName() != null ? post.getAuthorName() : holder.itemView.getContext().getString(R.string.adapter_post_default_user));
        if (post.isPinned()) {
            displayName = "📌 " + displayName;
        }
        UserRepository userRepo = new UserRepository(holder.itemView.getContext());
        if (userRepo.getActiveRewardBadgesCount(post.getUserId()) > 0) {
            displayName += " 🏆";
        }
        User postAuthor = userRepo.getUserById(post.getUserId());
        boolean isVerified = postAuthor != null && postAuthor.isVerified();
        CharSequence formattedName = ImageUtils.formatNameWithVerifiedBadge
                (holder.itemView.getContext(), displayName, isVerified);
        holder.tvPostAuthorName.setText(formattedName);
        holder.tvPostTime.setText(formatTime(post.getCreatedAt(), holder.itemView.getContext()));

        if (holder.layoutMurDeUser2 != null) {
            if (post.getWallUserId() > 0 && post.getWallUserName() != null && !post.getWallUserName().trim().isEmpty()) {
                holder.layoutMurDeUser2.setVisibility(View.VISIBLE);
                if (holder.publicationMurU2 != null) {
                    holder.publicationMurU2.setText("(" + displayName + " a publié sur le mur de ");
                }
                if (holder.nomDeUser2 != null) {
                    holder.nomDeUser2.setText(post.getWallUserName() + ")");
                }
            } else {
                holder.layoutMurDeUser2.setVisibility(View.GONE);
            }
        }

        ImageUtils.loadProfileImage(holder.itemView.getContext(),
                post.getAuthorProfileImage(), holder.imgPostAuthorAvatar);
        View.OnClickListener authorClickListener = v -> {
            Intent intent = new Intent(v.getContext(), UserPageActivity.class);
            intent.putExtra("user_id", post.getUserId());
            v.getContext().startActivity(intent);
        };
        holder.imgPostAuthorAvatar.setOnClickListener(authorClickListener);
        holder.tvPostAuthorName.setOnClickListener(authorClickListener);

        View.OnClickListener postClickListener = v -> {
            Intent intent = new Intent(v.getContext(), CommenterActivity.class);
            intent.putExtra("post_id", post.getId());
            v.getContext().startActivity(intent);
        };

        if (post.getContent() != null && !post.getContent().trim().isEmpty()) {
            holder.tvPostContent.setVisibility(View.VISIBLE);
            setupClickableSpans(holder.tvPostContent, post.getContent(), holder.itemView.getContext());
            holder.tvPostContent.setOnClickListener(postClickListener);
        } else {
            holder.tvPostContent.setVisibility(View.GONE);
        }

        // Image(s) du post (Support 4-quadrant Facebook style)
        java.util.List<String> imageList = post.getImageList();
        if (imageList.isEmpty() && post.getImagePath() != null && !post.getImagePath().trim().isEmpty() && !post.getImagePath().equalsIgnoreCase("null")) {
            imageList.add(post.getImagePath().trim());
        }

        if (!imageList.isEmpty()) {
            if (imageList.size() == 1) {
                if (holder.layoutPostMultiImageGrid != null) {
                    holder.layoutPostMultiImageGrid.setVisibility(View.GONE);
                }
                if (holder.layoutPostImageContainer != null) {
                    holder.layoutPostImageContainer.setVisibility(View.VISIBLE);
                }
                holder.imgPostImage.setVisibility(View.VISIBLE);
                ImageUtils.loadFullImage(holder.itemView.getContext(), imageList.get(0), holder.imgPostImage);

                if (post.isSensitive()) {
                    if (holder.layoutSensitiveOverlay != null) {
                        holder.layoutSensitiveOverlay.setVisibility(View.VISIBLE);
                    }
                    holder.imgPostImage.setAlpha(0.2f);
                    if (holder.btnRevealSensitive != null) {
                        holder.btnRevealSensitive.setOnClickListener(v -> {
                            if (holder.layoutSensitiveOverlay != null) {
                                holder.layoutSensitiveOverlay.setVisibility(View.GONE);
                            }
                            holder.imgPostImage.setAlpha(1.0f);
                        });
                    }
                } else {
                    if (holder.layoutSensitiveOverlay != null) {
                        holder.layoutSensitiveOverlay.setVisibility(View.GONE);
                    }
                    holder.imgPostImage.setAlpha(1.0f);
                }

                View.OnClickListener singleImageClickListener = v -> {
                    if (!post.isSensitive() || (holder.layoutSensitiveOverlay != null && holder.layoutSensitiveOverlay.getVisibility() == View.GONE)) {
                        if (listener != null) {
                            listener.onImageClick(post);
                        }
                    }
                };

                holder.imgPostImage.setOnClickListener(singleImageClickListener);
                if (holder.layoutPostImageContainer != null) {
                    holder.layoutPostImageContainer.setOnClickListener(singleImageClickListener);
                }

                View.OnLongClickListener singleImageLongClickListener = v -> {
                    if (post.getUserId() == currentUserId) {
                        showPostActionDialog(holder.itemView.getContext(), post);
                        return true;
                    }
                    return false;
                };
                holder.imgPostImage.setOnLongClickListener(singleImageLongClickListener);
                if (holder.layoutPostImageContainer != null) {
                    holder.layoutPostImageContainer.setOnLongClickListener(singleImageLongClickListener);
                }
            } else {
                if (holder.layoutPostImageContainer != null) {
                    holder.layoutPostImageContainer.setVisibility(View.GONE);
                }
                if (holder.layoutPostMultiImageGrid != null) {
                    holder.layoutPostMultiImageGrid.setVisibility(View.VISIBLE);
                }

                ImageView[] grids = new ImageView[]{holder.imgGrid1, holder.imgGrid2, holder.imgGrid3, holder.imgGrid4};
                for (int i = 0; i < 4; i++) {
                    if (grids[i] != null) {
                        if (i < imageList.size()) {
                            grids[i].setVisibility(View.VISIBLE);
                            ImageUtils.loadPostImage(holder.itemView.getContext(), imageList.get(i), grids[i]);
                        } else {
                            grids[i].setVisibility(View.GONE);
                        }
                    }
                }

                if (holder.tvMorePhotosOverlay != null) {
                    if (imageList.size() > 4) {
                        holder.tvMorePhotosOverlay.setVisibility(View.VISIBLE);
                        int remaining = imageList.size() - 4;
                        holder.tvMorePhotosOverlay.setText("+" + remaining);
                    } else {
                        holder.tvMorePhotosOverlay.setVisibility(View.GONE);
                    }
                }

                View.OnClickListener gridClickListener = v -> {
                    if (listener != null) {
                        listener.onImageClick(post);
                    }
                };
                if (holder.layoutPostMultiImageGrid != null) holder.layoutPostMultiImageGrid.setOnClickListener(gridClickListener);
                if (holder.imgGrid1 != null) holder.imgGrid1.setOnClickListener(gridClickListener);
                if (holder.imgGrid2 != null) holder.imgGrid2.setOnClickListener(gridClickListener);
                if (holder.imgGrid3 != null) holder.imgGrid3.setOnClickListener(gridClickListener);
                if (holder.imgGrid4 != null) holder.imgGrid4.setOnClickListener(gridClickListener);
                if (holder.tvMorePhotosOverlay != null) holder.tvMorePhotosOverlay.setOnClickListener(gridClickListener);
            }
        } else {
            if (holder.layoutPostImageContainer != null) {
                holder.layoutPostImageContainer.setVisibility(View.GONE);
            }
            if (holder.layoutPostMultiImageGrid != null) {
                holder.layoutPostMultiImageGrid.setVisibility(View.GONE);
            }
            holder.imgPostImage.setOnClickListener(null);
            holder.imgPostImage.setOnLongClickListener(null);
        }

        // Vidéo du post
        if (post.getVideoPath() != null && !post.getVideoPath().trim().isEmpty()) {
            if (holder.layoutPostVideo != null) {
                holder.layoutPostVideo.setVisibility(View.VISIBLE);
                if (holder.imgPostVideoThumbnail != null) {
                    ImageUtils.loadVideoThumbnail(holder.itemView.getContext(), post.getVideoPath(), holder.imgPostVideoThumbnail);
                }
                View.OnClickListener videoClickListener = v -> {
                    if (listener != null) {
                        listener.onVideoClick(post.getVideoPath());
                    }
                };
                holder.layoutPostVideo.setOnClickListener(videoClickListener);
                if (holder.ibPlayPostVideo != null) {
                    holder.ibPlayPostVideo.setOnClickListener(videoClickListener);
                }
            }
        } else {
            if (holder.layoutPostVideo != null) {
                holder.layoutPostVideo.setVisibility(View.GONE);
            }
        }

        String stats = holder.itemView.getContext().getString(R.string.adapter_post_stats_format, post.getLikesCount(), post.getCommentsCount(), post.getSharesCount());
        holder.tvLikesCount.setText(stats);

        UserRepository uRepo = new UserRepository(holder.itemView.getContext());
        User currentUser = uRepo.getUserById(currentUserId);
        boolean isAdmin = currentUser != null && (currentUser.isAdmin() || uRepo.isSuperAdmin(currentUserId));
        if (holder.tvPostReportCount != null) {
            if (isAdmin && post.getReportCount() > 0) {
                holder.tvPostReportCount.setText(holder.itemView.getContext().getString(R.string.adapter_post_reports, post.getReportCount()));
                holder.tvPostReportCount.setVisibility(View.VISIBLE);
            } else {
                holder.tvPostReportCount.setVisibility(View.GONE);
            }
        }

        String reaction = post.getUserReactionType();
        int likesCount = post.getLikesCount();
        if ("LOVE".equalsIgnoreCase(reaction) || "❤️".equals(reaction)) {
            holder.btnLikePost.setText("❤️ " + likesCount);
            holder.btnLikePost.setTextColor(Color.RED);
        } else if ("HAHA".equalsIgnoreCase(reaction) || "😄".equals(reaction) || "😆".equals(reaction)) {
            holder.btnLikePost.setText("😄 " + likesCount);
            holder.btnLikePost.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_orange_reaction));
        } else if ("WOW".equalsIgnoreCase(reaction) || "😮".equals(reaction)) {
            holder.btnLikePost.setText("😮 " + likesCount);
            holder.btnLikePost.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.text_color_bleu));
        } else if ("SAD".equalsIgnoreCase(reaction) || "😢".equals(reaction)) {
            holder.btnLikePost.setText("😢 " + likesCount);
            holder.btnLikePost.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_purple_reaction));
        } else if ("ANGRY".equalsIgnoreCase(reaction) || "😡".equals(reaction)) {
            holder.btnLikePost.setText("😡 " + likesCount);
            holder.btnLikePost.setTextColor(Color.RED);
        } else if ("CARE".equalsIgnoreCase(reaction) || "🥰".equals(reaction)) {
            holder.btnLikePost.setText("🥰 " + likesCount);
            holder.btnLikePost.setTextColor(Color.RED);
        } else if ("LIKE".equalsIgnoreCase(reaction) || "👍".equals(reaction) || post.isLikedByCurrentUser()) {
            holder.btnLikePost.setText("👍 " + likesCount);
            holder.btnLikePost.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.text_color_bleu));
        } else if (reaction != null && !reaction.trim().isEmpty()) {
            holder.btnLikePost.setText(reaction + " " + likesCount);
            holder.btnLikePost.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.colorPrimary));
        } else {
            holder.btnLikePost.setText("👍 " + likesCount);
            holder.btnLikePost.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.black));
        }

        holder.btnLikePost.setOnClickListener(v -> {
            if (listener != null) {
                listener.onLikeClick(post);
            }
        });
        holder.btnLikePost.setOnLongClickListener(v -> {
            showReactionPopup(holder.itemView.getContext(), post);
            return true;
        });

        if (holder.btnCommentPost != null) {
            holder.btnCommentPost.setText("💬 " + post.getCommentsCount());
            holder.btnCommentPost.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onCommentClick(post);
                }
            });
        }

        if (holder.btnSharePost != null) {
            holder.btnSharePost.setText("↪️ " + post.getSharesCount());
            holder.btnSharePost.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onShareClick(post);
                }
            });
        }

        if (holder.btnReportPost != null) {
            holder.btnReportPost.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onReportClick(post);
                }
            });
        }

        if (holder.ibEditPost != null) {
            holder.ibEditPost.setVisibility(View.GONE);
        }
        if (holder.ibDeletePost != null) {
            holder.ibDeletePost.setVisibility(View.GONE);
        }

        holder.itemView.setOnLongClickListener(v -> {
            showPostActionDialog(holder.itemView.getContext(), post);
            return true;
        });
    }

    private void showPostActionDialog(android.content.Context context, Post post) {
        boolean isEditable = (post.getUserId() == currentUserId) && TimeUtils.isWithinHours(post.getCreatedAt(), 1);
        List<String> options = new java.util.ArrayList<>();

        if (post.getUserId() == currentUserId) {
            options.add(post.isPinned() ? context.getString(R.string.adapter_post_action_unpin_profile) : context.getString(R.string.adapter_post_action_pin_profile));
            if (isEditable) {
                options.add(context.getString(R.string.adapter_post_action_edit));
            }
            options.add(context.getString(R.string.adapter_post_action_delete));
        }

        List<String> extractedUrls = new java.util.ArrayList<>();
        if (post.getContent() != null) {
            java.util.regex.Matcher m = android.util.Patterns.WEB_URL.matcher(post.getContent());
            while (m.find()) {
                String url = m.group();
                if (!extractedUrls.contains(url)) {
                    extractedUrls.add(url);
                }
            }
        }

        if (!extractedUrls.isEmpty()) {
            options.add(context.getString(R.string.adapter_post_action_open_link, extractedUrls.get(0)));
            options.add(context.getString(R.string.adapter_post_action_copy_link));
        }

        options.add(post.isSavedByCurrentUser() ? context.getString(R.string.adapter_post_action_unsave) : context.getString(R.string.adapter_post_action_save));

        boolean hasTextContent = post.getContent() != null && !post.getContent().trim().isEmpty();
        if (hasTextContent) {
            options.add(context.getString(R.string.adapter_post_action_translate));
        }

        options.add(context.getString(R.string.cancel));

        String[] items = options.toArray(new String[0]);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.adapter_post_dialog_title))
                .setItems(items, (dialog1, which) -> {
                    String selected = items[which];
                    PostRepository repo = new PostRepository(context);

                    if (selected.contains("Épingler") || selected.contains("Désépingler")) {
                        boolean pinned = repo.togglePinPost(post.getId(), currentUserId);
                        es.dmoral.toasty.Toasty.info(context, pinned ? context.getString(R.string.adapter_post_toast_pinned) : context.getString(R.string.adapter_post_toast_unpinned), es.dmoral.toasty.Toasty.LENGTH_SHORT).show();
                    } else if (selected.contains("Modifier")) {
                        if (listener != null) {
                            listener.onEditClick(post);
                        }
                    } else if (selected.contains("Supprimer")) {
                        if (listener != null) {
                            listener.onDeleteClick(post);
                        }
                    } else if (selected.contains("Ouvrir le lien")) {
                        if (!extractedUrls.isEmpty()) {
                            String urlToOpen = extractedUrls.get(0);
                            if (!urlToOpen.startsWith("http://") && !urlToOpen.startsWith("https://")) {
                                urlToOpen = "https://" + urlToOpen;
                            }
                            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(urlToOpen));
                            context.startActivity(intent);
                        }
                    } else if (selected.contains("Copier le lien")) {
                        if (!extractedUrls.isEmpty()) {
                            android.content.ClipboardManager clipboard = (android.content.ClipboardManager) context.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                            android.content.ClipData clip = android.content.ClipData.newPlainText(context.getString(R.string.adapter_post_link_clip_label), extractedUrls.get(0));
                            if (clipboard != null) clipboard.setPrimaryClip(clip);
                            es.dmoral.toasty.Toasty.success(context, context.getString(R.string.adapter_post_toast_link_copied), es.dmoral.toasty.Toasty.LENGTH_SHORT).show();
                        }
                    } else if (selected.contains("Enregistrer") || selected.contains("Retirer des enregistrés")) {
                        boolean saved = repo.toggleSavePost(post.getId(), currentUserId);
                        es.dmoral.toasty.Toasty.info(context, saved ? context.getString(R.string.adapter_post_toast_saved) : context.getString(R.string.adapter_post_toast_unsaved), es.dmoral.toasty.Toasty.LENGTH_SHORT).show();
                    } else if (selected.contains("Traduire")) {
                        GeminiHelper.showTranslateDialog(context, post.getContent());
                    }
                })
                .show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.bg_rounded_dialog);
        }
    }

    private static final String[] ALL_REACTION_EMOJIS = new String[]{
        "👍", "❤️", "🥰", "😄", "😮", "😢", "😡",
        "👁️", "👍🏽", "☝🏽", "🐘", "🦣", "🦏", "🐓", "🐦", "🦅",
        "🍏", "⚽", "📚", "🔐", "🌟", "🐅", "🦮", "🐪", "🐫",
        "🐿️", "🦔", "🦌", "⭐"
    };

    private void showReactionPopup(android.content.Context context, Post post) {
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_reaction_picker, null);
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }

        android.widget.LinearLayout container = dialogView.findViewById(R.id.layoutReactionsContainer);
        if (container != null) {
            for (String emoji : ALL_REACTION_EMOJIS) {
                TextView tv = new TextView(context);
                int size = (int) (44 * context.getResources().getDisplayMetrics().density);
                tv.setLayoutParams(new android.widget.LinearLayout.LayoutParams(size, size));
                tv.setGravity(android.view.Gravity.CENTER);
                tv.setText(emoji);
                tv.setTextSize(24f);
                android.util.TypedValue outValue = new android.util.TypedValue();
                context.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true);
                tv.setBackgroundResource(outValue.resourceId);
                tv.setOnClickListener(v -> {
                    String type = emoji;
                    if ("👍".equals(emoji)) type = "LIKE";
                    else if ("❤️".equals(emoji)) type = "LOVE";
                    else if ("🥰".equals(emoji)) type = "CARE";
                    else if ("😄".equals(emoji)) type = "HAHA";
                    else if ("😮".equals(emoji)) type = "WOW";
                    else if ("😢".equals(emoji)) type = "SAD";
                    else if ("😡".equals(emoji)) type = "ANGRY";

                    if (listener != null) listener.onReactionClick(post, type);
                    dialog.dismiss();
                });
                container.addView(tv);
            }
        }

        dialog.show();
    }

    @Override
    public int getItemCount() {
        return postList.size();
    }

    /**
     * Formate et configure les hashtags (#) et mentions (@) cliquables dans un TextView.
     * Les hashtags ouvrent le filtre de recherche et les mentions redirigent vers le profil de l'utilisateur.
     */
    public static void setupClickableSpans(TextView textView, String content, android.content.Context context) {
        if (textView == null || content == null || content.trim().isEmpty()) return;

        android.text.SpannableString spannableString = new android.text.SpannableString(content);
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(#\\w+|@\\w+)");
        java.util.regex.Matcher matcher = pattern.matcher(content);

        while (matcher.find()) {
            final String match = matcher.group();
            int start = matcher.start();
            int end = matcher.end();

            android.text.style.ClickableSpan clickableSpan = new android.text.style.ClickableSpan() {
                @Override
                public void onClick(@NonNull View widget) {
                    if (match.startsWith("#")) {
                        if (context instanceof AcceuilActivity) {
                            ((AcceuilActivity) context).filterPostsByTag(match);
                        } else {
                            Intent intent = new Intent(context, AcceuilActivity.class);
                            intent.putExtra("search_query", match);
                            context.startActivity(intent);
                        }
                    } else if (match.startsWith("@")) {
                        String username = match.substring(1);
                        Intent intent = new Intent(context, UserPageActivity.class);
                        intent.putExtra("user_name", username);
                        context.startActivity(intent);
                    }
                }

                @Override
                public void updateDrawState(@NonNull android.text.TextPaint ds) {
                    super.updateDrawState(ds);
                    ds.setUnderlineText(false);
                    if (match.startsWith("#")) {
                        ds.setColor(androidx.core.content.ContextCompat.getColor(textView.getContext(), R.color.text_color_bleu));
                    } else {
                        ds.setColor(androidx.core.content.ContextCompat.getColor(textView.getContext(), R.color.green));
                    }
                }
            };

            spannableString.setSpan(clickableSpan, start, end, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }

        textView.setText(spannableString);
        textView.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
    }

    private String formatTime(String dateTime, android.content.Context context) {
        try {
            if (dateTime == null || dateTime.trim().isEmpty()) {
                return context != null ? context.getString(R.string.adapter_time_just_now) : "À l'instant";
            }
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = inputFormat.parse(dateTime);
            if (date == null) return context != null ? context.getString(R.string.adapter_time_just_now) : "À l'instant";

            SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM", Locale.getDefault());
            SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
            String dateStr = dateFormat.format(date);
            String timeStr = timeFormat.format(date);

            if (context != null) {
                return context.getString(R.string.post_time_at_format, dateStr, timeStr);
            }
            return dateStr + " à " + timeStr;
        } catch (Exception e) {
            return context != null ? context.getString(R.string.adapter_time_just_now) : "À l'instant";
        }
    }

    public static class PostViewHolder extends RecyclerView.ViewHolder {

        ImageView imgPostAuthorAvatar;
        TextView tvPostAuthorName;
        TextView tvPostTime;
        ImageButton ibEditPost;
        ImageButton ibDeletePost;
        TextView tvPostContent;
        ImageView imgPostImage;
        View layoutPostImageContainer;
        View layoutSensitiveOverlay;
        Button btnRevealSensitive;

        View layoutPostMultiImageGrid;
        ImageView imgGrid1, imgGrid2, imgGrid3, imgGrid4;
        TextView tvMorePhotosOverlay;

        View layoutPostVideo;
        ImageView imgPostVideoThumbnail;
        ImageView ibPlayPostVideo;

        Button btnLikePost;
        Button btnCommentPost;
        Button btnSharePost;
        Button btnReportPost;
        TextView tvLikesCount;
        TextView tvPostReportCount;
        View layoutMurDeUser2;
        TextView publicationMurU2;
        TextView nomDeUser2;

        public PostViewHolder(@NonNull View itemView) {
            super(itemView);

            imgPostAuthorAvatar = itemView.findViewById(R.id.imgPostAuthorAvatar);
            tvPostAuthorName = itemView.findViewById(R.id.tvPostAuthorName);
            tvPostTime = itemView.findViewById(R.id.tvPostTime);
            ibEditPost = itemView.findViewById(R.id.ibEditPost);
            ibDeletePost = itemView.findViewById(R.id.ibDeletePost);
            tvPostContent = itemView.findViewById(R.id.tvPostContent);
            imgPostImage = itemView.findViewById(R.id.imgPostImage);
            layoutPostImageContainer = itemView.findViewById(R.id.layoutPostImageContainer);
            layoutSensitiveOverlay = itemView.findViewById(R.id.layoutSensitiveOverlay);
            btnRevealSensitive = itemView.findViewById(R.id.btnRevealSensitive);

            layoutPostMultiImageGrid = itemView.findViewById(R.id.layoutPostMultiImageGrid);
            imgGrid1 = itemView.findViewById(R.id.imgGrid1);
            imgGrid2 = itemView.findViewById(R.id.imgGrid2);
            imgGrid3 = itemView.findViewById(R.id.imgGrid3);
            imgGrid4 = itemView.findViewById(R.id.imgGrid4);
            tvMorePhotosOverlay = itemView.findViewById(R.id.tvMorePhotosOverlay);

            layoutPostVideo = itemView.findViewById(R.id.layoutPostVideo);
            imgPostVideoThumbnail = itemView.findViewById(R.id.imgPostVideoThumbnail);
            ibPlayPostVideo = itemView.findViewById(R.id.ibPlayPostVideo);

            btnLikePost = itemView.findViewById(R.id.btnLikePost);
            btnCommentPost = itemView.findViewById(R.id.btnCommentPost);
            btnSharePost = itemView.findViewById(R.id.btnSharePost);
            btnReportPost = itemView.findViewById(R.id.btnReportPost);
            tvLikesCount = itemView.findViewById(R.id.tvLikesCount);
            tvPostReportCount = itemView.findViewById(R.id.tvPostReportCount);
            layoutMurDeUser2 = itemView.findViewById(R.id.layout_mur_de_user2);
            publicationMurU2 = itemView.findViewById(R.id.publicationMurU2);
            nomDeUser2 = itemView.findViewById(R.id.nom_de_user2);
        }
    }
}
