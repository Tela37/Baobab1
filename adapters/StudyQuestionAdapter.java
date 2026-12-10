package td.teladoum.baobab.adapters;

import android.graphics.Color;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import td.teladoum.baobab.R;
import td.teladoum.baobab.models.StudyQuestion;
import td.teladoum.baobab.utils.ImageUtils;

public class StudyQuestionAdapter extends RecyclerView.Adapter<StudyQuestionAdapter.ViewHolder> {

    private final List<StudyQuestion> questionList;
    private final OnQuestionClickListener listener;

    public interface OnQuestionClickListener {
        void onQuestionClick(StudyQuestion question);
    }

    public StudyQuestionAdapter(List<StudyQuestion> questionList, OnQuestionClickListener listener) {
        this.questionList = questionList;
        this.listener = listener;
    }

    public void updateData(List<StudyQuestion> newList) {
        if (newList == null) return;
        questionList.clear();
        questionList.addAll(newList);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_study_question, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        StudyQuestion q = questionList.get(position);

        holder.tvAuthorName.setText(q.getAuthorName() != null ? q.getAuthorName() : holder.itemView.getContext().getString(R.string.adapter_study_default_student));
        holder.tvQuestionTime.setText(formatTime(q.getCreatedAt(), holder.itemView.getContext()));
        holder.tvQuestionCategory.setText(q.getCategory() != null ? q.getCategory() : holder.itemView.getContext().getString(R.string.adapter_book_default_level));
        holder.tvQuestionTitle.setText(q.getTitle());
        holder.tvQuestionContent.setText(q.getContent());

        boolean isVideo = isVideoPath(q.getImagePath());
        boolean isPdf = isPdfPath(q.getImagePath());

        if (q.getImagePath() != null && !q.getImagePath().trim().isEmpty()) {
            if (isVideo) {
                holder.imgQuestionImage.setVisibility(View.GONE);
                if (holder.layoutQuestionPdf != null) holder.layoutQuestionPdf.setVisibility(View.GONE);
                if (holder.layoutQuestionVideo != null) {
                    holder.layoutQuestionVideo.setVisibility(View.VISIBLE);
                    ImageUtils.loadVideoThumbnail(holder.itemView.getContext(), q.getImagePath(), holder.imgQuestionVideoThumbnail);
                    View.OnClickListener videoClick = v -> {
                        android.content.Intent intent = new android.content.Intent(v.getContext(), td.teladoum.baobab.activities.VideoPlayerActivity.class);
                        intent.putExtra("video_url", q.getImagePath());
                        intent.putExtra("video_title", q.getTitle());
                        v.getContext().startActivity(intent);
                    };
                    holder.layoutQuestionVideo.setOnClickListener(videoClick);
                    if (holder.ibPlayQuestionVideo != null) holder.ibPlayQuestionVideo.setOnClickListener(videoClick);
                }
            } else if (isPdf) {
                holder.imgQuestionImage.setVisibility(View.GONE);
                if (holder.layoutQuestionVideo != null) holder.layoutQuestionVideo.setVisibility(View.GONE);
                if (holder.layoutQuestionPdf != null) {
                    holder.layoutQuestionPdf.setVisibility(View.VISIBLE);
                    if (holder.tvPdfFileName != null) {
                        String path = q.getImagePath();
                        String displayName = holder.itemView.getContext().getString(R.string.adapter_study_pdf_attached);
                        if (path != null) {
                            try {
                                Uri uri = Uri.parse(path);
                                String lastSegment = uri.getLastPathSegment();
                                if (lastSegment != null && !lastSegment.isEmpty()) {
                                    displayName = Uri.decode(lastSegment);
                                    int underscoreIdx = displayName.indexOf('_');
                                    if (underscoreIdx != -1 && underscoreIdx < 15) {
                                        boolean allDigits = true;
                                        for (int i = 0; i < underscoreIdx; i++) {
                                            if (!Character.isDigit(displayName.charAt(i))) {
                                                allDigits = false;
                                                break;
                                            }
                                        }
                                        if (allDigits) {
                                            displayName = displayName.substring(underscoreIdx + 1);
                                        }
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                        holder.tvPdfFileName.setText(displayName);
                    }
                    View.OnClickListener pdfClick = v -> {
                        android.content.Intent intent = new android.content.Intent(v.getContext(), td.teladoum.baobab.ui.learning.PdfViewerActivity.class);
                        intent.putExtra("pdf_path", q.getImagePath());
                        intent.putExtra("pdf_title", q.getTitle());
                        intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        v.getContext().startActivity(intent);
                    };
                    holder.layoutQuestionPdf.setOnClickListener(pdfClick);
                    if (holder.btnOpenPdfPreview != null) holder.btnOpenPdfPreview.setOnClickListener(pdfClick);
                }
            } else {
                if (holder.layoutQuestionVideo != null) holder.layoutQuestionVideo.setVisibility(View.GONE);
                if (holder.layoutQuestionPdf != null) holder.layoutQuestionPdf.setVisibility(View.GONE);
                holder.imgQuestionImage.setVisibility(View.VISIBLE);
                ImageUtils.loadFullImage(holder.itemView.getContext(), q.getImagePath(), holder.imgQuestionImage);
            }
        } else {
            holder.imgQuestionImage.setVisibility(View.GONE);
            if (holder.layoutQuestionVideo != null) holder.layoutQuestionVideo.setVisibility(View.GONE);
            if (holder.layoutQuestionPdf != null) holder.layoutQuestionPdf.setVisibility(View.GONE);
        }

        ImageUtils.loadProfileImage(holder.itemView.getContext(), q.getAuthorProfileImage(), holder.imgAuthorAvatar);

        holder.tvRepliesCount.setText(holder.itemView.getContext().getString(R.string.adapter_study_replies_count_format, q.getRepliesCount()));
        holder.btnLikeQuestion.setText(holder.itemView.getContext().getString(R.string.adapter_study_likes_count_format, q.getLikesCount()));
        holder.btnLikeQuestion.setTextColor(q.isLikedByCurrentUser() ? Color.GRAY : androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.grey_777777));

        holder.btnLikeQuestion.setOnClickListener(v -> {
            td.teladoum.baobab.repositories.StudyHelpRepository repo = new td.teladoum.baobab.repositories.StudyHelpRepository(v.getContext());
            td.teladoum.baobab.utils.SessionManager sm = new td.teladoum.baobab.utils.SessionManager(v.getContext());
            boolean liked = repo.toggleLikeQuestion(q.getId(), sm.getUserId(), () -> {});
            holder.btnLikeQuestion.setText(holder.itemView.getContext().getString(R.string.adapter_study_likes_count_format, q.getLikesCount()));
            holder.btnLikeQuestion.setTextColor(liked ? Color.RED :
                    androidx.core.content.ContextCompat.getColor(holder.itemView.getContext(), R.color.grey_777777));
        });

        holder.btnShareQuestion.setOnClickListener(v -> {
            android.content.Intent shareIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(android.content.Intent.EXTRA_SUBJECT, q.getTitle());
            shareIntent.putExtra(android.content.Intent.EXTRA_TEXT, q.getTitle() + "\n\n" + q.getContent() + (q.getImagePath() != null ? "\n\n" + v.getContext().getString(R.string.adapter_study_attachment_prefix, q.getImagePath()) : ""));
            v.getContext().startActivity(android.content.Intent.createChooser(shareIntent, v.getContext().getString(R.string.adapter_study_share_subject)));
        });

        holder.btnReportQuestion.setOnClickListener(v -> {
            new androidx.appcompat.app.AlertDialog.Builder(v.getContext())
                    .setTitle(v.getContext().getString(R.string.adapter_study_dialog_report_title))
                    .setMessage(v.getContext().getString(R.string.adapter_study_dialog_report_msg))
                    .setPositiveButton(v.getContext().getString(R.string.adapter_btn_report), (dialog, which) -> {
                        td.teladoum.baobab.repositories.StudyHelpRepository repo = new td.teladoum.baobab.repositories.StudyHelpRepository(v.getContext());
                        repo.reportQuestion(q.getId(), () -> {
                            int currentPos = holder.getAdapterPosition();
                            if (currentPos != RecyclerView.NO_POSITION && currentPos < questionList.size()) {
                                questionList.remove(currentPos);
                                notifyItemRemoved(currentPos);
                            }
                            es.dmoral.toasty.Toasty.success(v.getContext(), v.getContext().getString(R.string.adapter_study_toast_reported), es.dmoral.toasty.Toasty.LENGTH_SHORT).show();
                        });
                    })
                    .setNegativeButton(v.getContext().getString(R.string.cancel), null)
                    .show();
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onQuestionClick(q);
            }
        });
    }

    @Override
    public int getItemCount() {
        return questionList.size();
    }

    private boolean isVideoPath(String path) {
        if (path == null) return false;
        String lower = path.toLowerCase();
        return lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".avi") ||
                lower.contains("youtube.com") || lower.contains("youtu.be");
    }

    private boolean isPdfPath(String path) {
        if (path == null) return false;
        String lower = path.toLowerCase();
        return lower.endsWith(".pdf") || lower.contains("pdf");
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
        ImageView imgAuthorAvatar, imgQuestionImage, imgQuestionVideoThumbnail, ibPlayQuestionVideo;
        View layoutQuestionVideo, layoutQuestionPdf;
        TextView tvAuthorName, tvQuestionTime, tvQuestionCategory, tvQuestionTitle, tvQuestionContent, tvRepliesCount, tvPdfFileName;
        TextView btnLikeQuestion, btnShareQuestion, btnReportQuestion;
        android.widget.Button btnOpenPdfPreview;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imgAuthorAvatar = itemView.findViewById(R.id.imgAuthorAvatar);
            imgQuestionImage = itemView.findViewById(R.id.imgQuestionImage);
            layoutQuestionVideo = itemView.findViewById(R.id.layoutQuestionVideo);
            imgQuestionVideoThumbnail = itemView.findViewById(R.id.imgQuestionVideoThumbnail);
            ibPlayQuestionVideo = itemView.findViewById(R.id.ibPlayQuestionVideo);
            layoutQuestionPdf = itemView.findViewById(R.id.layoutQuestionPdf);
            tvPdfFileName = itemView.findViewById(R.id.tvPdfFileName);
            btnOpenPdfPreview = itemView.findViewById(R.id.btnOpenPdfPreview);
            tvAuthorName = itemView.findViewById(R.id.tvAuthorName);
            tvQuestionTime = itemView.findViewById(R.id.tvQuestionTime);
            tvQuestionCategory = itemView.findViewById(R.id.tvQuestionCategory);
            tvQuestionTitle = itemView.findViewById(R.id.tvQuestionTitle);
            tvQuestionContent = itemView.findViewById(R.id.tvQuestionContent);
            tvRepliesCount = itemView.findViewById(R.id.tvRepliesCount);
            btnLikeQuestion = itemView.findViewById(R.id.btnLikeQuestion);
            btnShareQuestion = itemView.findViewById(R.id.btnShareQuestion);
            btnReportQuestion = itemView.findViewById(R.id.btnReportQuestion);
        }
    }
}
