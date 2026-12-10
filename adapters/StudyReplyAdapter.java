package td.teladoum.baobab.adapters;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import td.teladoum.baobab.models.StudyReply;
import td.teladoum.baobab.utils.ImageUtils;

@SuppressLint({"NotifyDataSetChanged", "SetTextI18n"})
public class StudyReplyAdapter extends RecyclerView.Adapter<StudyReplyAdapter.ViewHolder> {

    private final List<StudyReply> replyList;
    private final int currentUserId;
    private final OnReplyActionListener listener;

    public interface OnReplyActionListener {
        void onEditReply(StudyReply reply);

        void onReportReply(StudyReply reply);

        void onLikeReply(StudyReply reply);

        void onReactionReply(StudyReply reply, String reactionType);
    }

    public StudyReplyAdapter(List<StudyReply> replyList, int currentUserId, OnReplyActionListener listener) {
        this.replyList = replyList;
        this.currentUserId = currentUserId;
        this.listener = listener;
    }

    public void updateData(List<StudyReply> newList) {
        if (newList == null) return;
        replyList.clear();
        replyList.addAll(newList);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_comment, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        StudyReply r = replyList.get(position);

        holder.tvCommentAuthorName.setText(r.getAuthorName() != null ? r.getAuthorName() : holder.itemView.getContext().getString(R.string.adapter_reply_default_author));
        holder.tvCommentContent.setText(r.getContent());
        holder.tvCommentTime.setText(formatTime(r.getCreatedAt(), holder.itemView.getContext()));

        ImageUtils.loadProfileImage(holder.itemView.getContext(), r.getAuthorProfileImage(), holder.imgCommentAuthorAvatar);

        if (r.getImagePath() != null && !r.getImagePath().trim().isEmpty()) {
            if (holder.imgCommentImage != null) {
                holder.imgCommentImage.setVisibility(View.VISIBLE);
                boolean isVideo = r.getImagePath().toLowerCase().endsWith(".mp4") || r.getImagePath().toLowerCase().contains("youtube") || r.getImagePath().toLowerCase().endsWith(".mov") || r.getImagePath().toLowerCase().endsWith(".avi");
                if (isVideo) {
                    ImageUtils.loadVideoThumbnail(holder.itemView.getContext(), r.getImagePath(), holder.imgCommentImage);
                } else {
                    ImageUtils.loadStoryImage(holder.itemView.getContext(), r.getImagePath(), holder.imgCommentImage);
                }
                holder.imgCommentImage.setOnClickListener(v -> {
                    if (isVideo) {
                        android.content.Intent intent = new android.content.Intent(v.getContext(), td.teladoum.baobab.activities.VideoPlayerActivity.class);
                        intent.putExtra("video_url", r.getImagePath());
                        intent.putExtra("video_title", v.getContext().getString(R.string.adapter_video_tutorial_title));
                        v.getContext().startActivity(intent);
                    } else {
                        ImageUtils.loadFullImage(v.getContext(), r.getImagePath(), holder.imgCommentImage);
                    }
                });
            }
        } else {
            if (holder.imgCommentImage != null) holder.imgCommentImage.setVisibility(View.GONE);
        }

        if (holder.tvReplyComment != null) {
            holder.tvReplyComment.setVisibility(View.VISIBLE);
            holder.tvReplyComment.setOnClickListener(v -> {
                if (listener != null) listener.onEditReply(r);
            });
        }

        if (holder.tvLikeComment != null) {
            holder.tvLikeComment.setVisibility(View.VISIBLE);
            String reaction = r.getUserReactionType();
            if ("LOVE".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_love));
                holder.tvLikeComment.setTextColor(android.graphics.Color.RED);

            } else if ("CARE".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_care));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_orange_reaction));
            }
            else if ("HAHA".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_haha));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_orange_reaction));
            } else if ("WOW".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_wow));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.text_color_bleu));
            } else if ("SAD".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_sad));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.color_purple_reaction));
            } else if ("ANGRY".equalsIgnoreCase(reaction)) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_angry));
                holder.tvLikeComment.setTextColor(android.graphics.Color.RED);
            } else if ("LIKE".equalsIgnoreCase(reaction) || r.isLikedByCurrentUser()) {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_like));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat
                        .getColor(holder.itemView.getContext(), R.color.color_like_red));
            } else {
                holder.tvLikeComment.setText(holder.itemView.getContext().getString(R.string.adapter_reaction_like_simple));
                holder.tvLikeComment.setTextColor(androidx.core.content.ContextCompat
                        .getColor(holder.itemView.getContext(), R.color.color_blue_action));
            }

            holder.tvLikeComment.setOnClickListener(v -> {
                if (listener != null) listener.onLikeReply(r);
            });
            holder.tvLikeComment.setOnLongClickListener(v -> {
                showReactionPopup(holder.itemView.getContext(), r);
                return true;
            });
        }

        if (holder.tvCommentLikesCount != null) {
            if (r.getLikesCount() > 0) {
                holder.tvCommentLikesCount.setVisibility(View.VISIBLE);
                holder.tvCommentLikesCount.setText(holder.itemView.getContext().getString(R.string.adapter_likes_count_format, r.getLikesCount()));
            } else {
                holder.tvCommentLikesCount.setVisibility(View.GONE);
            }
        }

        if (holder.tvReportComment != null) {
            holder.tvReportComment.setVisibility(View.VISIBLE);
            holder.tvReportComment.setOnClickListener(v -> {
                if (listener != null) listener.onReportReply(r);
            });
        }

        holder.itemView.setOnLongClickListener(v -> {
            boolean isAuthor = (r.getUserId() == currentUserId);
            String[] options = isAuthor ? new String[]{v.getContext().getString(R.string.adapter_reply_action_edit), v.getContext().getString(R.string.adapter_btn_report), v.getContext().getString(R.string.cancel)}
                    : new String[]{v.getContext().getString(R.string.adapter_reply_action_report), v.getContext().getString(R.string.cancel)};

            new AlertDialog.Builder(v.getContext())
                    .setTitle(v.getContext().getString(R.string.adapter_reply_dialog_options_title))
                    .setItems(options, (dialog, which) -> {
                        if (isAuthor) {
                            switch (which) {
                                case 0:
                                    if (listener != null) listener.onEditReply(r);
                                    break;
                                case 1:
                                    if (listener != null) listener.onReportReply(r);
                                    break;
                            }
                        } else {
                            if (which == 0) {
                                if (listener != null) listener.onReportReply(r);
                            }
                        }
                    })
                    .show();
            return true;
        });
    }

    private void showReactionPopup(android.content.Context context, StudyReply reply) {
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_reaction_picker, null);
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }

        android.widget.LinearLayout container = dialogView.findViewById(R.id.layoutReactionsContainer);
        if (container != null) {
            String[] emojis = new String[]{
                "👍", "❤️", "🥰", "😄", "😮", "😢", "😡",
                "👁️", "👍🏽", "☝🏽", "🐘", "🦣", "🦏", "🐓", "🐦", "🦅",
                "🍏", "⚽", "📚", "🔐", "🌟", "🐅", "🦮", "🐪", "🐫",
                "🐿️", "🦔", "🦌", "⭐"
            };
            for (String emoji : emojis) {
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

                    if (listener != null) listener.onReactionReply(reply, type);
                    dialog.dismiss();
                });
                container.addView(tv);
            }
        }

        dialog.show();
    }

    @Override
    public int getItemCount() {
        return replyList.size();
    }

    private String formatTime(String dateTime, android.content.Context context) {
        try {
            if (dateTime == null || dateTime.trim().isEmpty()) return context != null ? context.getString(R.string.adapter_time_just_now) : "À l'instant";
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = inputFormat.parse(dateTime);
            if (date == null) return context != null ? context.getString(R.string.adapter_time_just_now) : "À l'instant";
            SimpleDateFormat outputFormat = new SimpleDateFormat("dd/MM à HH:mm", Locale.getDefault());
            return outputFormat.format(date);
        } catch (Exception e) {
            return context != null ? context.getString(R.string.adapter_time_just_now) : "À l'instant";
        }
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView imgCommentAuthorAvatar, imgCommentImage;
        TextView tvCommentAuthorName, tvCommentContent, tvCommentTime, tvReplyComment, tvLikeComment, tvCommentLikesCount, tvReportComment;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imgCommentAuthorAvatar = itemView.findViewById(R.id.imgCommentAuthorAvatar);
            imgCommentImage = itemView.findViewById(R.id.imgCommentImage);
            tvCommentAuthorName = itemView.findViewById(R.id.tvCommentAuthorName);
            tvCommentContent = itemView.findViewById(R.id.tvCommentContent);
            tvCommentTime = itemView.findViewById(R.id.tvCommentTime);
            tvReplyComment = itemView.findViewById(R.id.tvReplyComment);
            tvLikeComment = itemView.findViewById(R.id.tvLikeComment);
            tvCommentLikesCount = itemView.findViewById(R.id.tvCommentLikesCount);
            tvReportComment = itemView.findViewById(R.id.tvReportComment);
        }
    }
}
