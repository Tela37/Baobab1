package td.teladoum.baobab.activities;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.CommentAdapter;
import td.teladoum.baobab.helpers.DialogUtils;
import td.teladoum.baobab.models.Comment;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.CommentRepository;
import td.teladoum.baobab.repositories.NotificationRepository;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité d'affichage et d'ajout de commentaires sur une publication.
 * Affiche la publication cible, la liste des commentaires et permet de répondre spécifiquement à un commentaire.
 */
public class CommenterActivity extends AppCompatActivity {

    private ImageView imgPostAuthorAvatar, imgPostImage;
    private TextView tvPostAuthorName, tvPostTime, tvPostContent;
    private Button btnLikePost, btnCommentCount, btnSharePost, btnReportPost;
    private TextView tvLikesCount, tvCommentsCount, tvSharesCount;

    private RecyclerView rvComments;
    private LinearLayout layoutReplyingTo;
    private TextView tvReplyingToUser;
    private ImageButton ibCancelReply;

    private EditText etCommentInput;
    private ImageButton btnSendComment;

    private PostRepository postRepository;
    private CommentRepository commentRepository;
    private UserRepository userRepository;
    private NotificationRepository notificationRepository;
    private SessionManager sessionManager;

    private CommentAdapter commentAdapter;
    private final List<Comment> commentList = new ArrayList<>();

    private int postId;
    private int currentUserId;
    private Post currentPost;
    private Integer replyingToCommentId = null;
    private int selectedImageIndex = 0;

    private ImageButton ibAttachImage;
    private View layoutCommentImagePreview;
    private ImageView imgCommentImagePreview;
    private ImageButton ibCancelCommentImage;
    private Uri selectedCommentImageUri = null;

    private final ActivityResultLauncher<Intent> commentGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        selectedCommentImageUri = uri;
                        if (layoutCommentImagePreview != null) layoutCommentImagePreview.setVisibility(View.VISIBLE);
                        if (imgCommentImagePreview != null) {
                            ImageUtils.loadFullImage(this, uri.toString(), imgCommentImagePreview);
                        }
                        Toasty.info(this, getString(R.string.comment_image_attached_toast), Toasty.LENGTH_SHORT).show();
                    }
                }
            });

    /**
     * Point d'entrée de l'activité des commentaires : récupération de l'ID du post
     * depuis l'intent et initialisation de l'interface.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_commenter);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarCommenter);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        postId = getIntent().getIntExtra("post_id", -1);
        if (postId == -1) {
            finish();
            return;
        }

        postRepository = new PostRepository(this);
        commentRepository = new CommentRepository(this);
        userRepository = new UserRepository(this);
        notificationRepository = new NotificationRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        initViews();
        setupRecyclerView();
        setupMentionWatcher();

        loadPostDetails();
        loadComments();

        btnLikePost.setOnClickListener(v -> showReactionPopup());
        btnLikePost.setOnLongClickListener(v -> {
            showReactionPopup();
            return true;
        });
        btnSharePost.setOnClickListener(v -> sharePost());
        btnReportPost.setOnClickListener(v -> showReportDialog());
        btnSendComment.setOnClickListener(v -> submitComment());
        ibCancelReply.setOnClickListener(v -> cancelReplyMode());
    }

    /**
     * Initialise et lie les vues graphiques de l'activité des commentaires
     * (détails de la publication, champ de saisie, bouton d'envoi et liste des commentaires).
     */
    private void initViews() {
        imgPostAuthorAvatar = findViewById(R.id.imgPostAuthorAvatar);
        tvPostAuthorName = findViewById(R.id.tvPostAuthorName);
        tvPostTime = findViewById(R.id.tvPostTime);
        tvPostContent = findViewById(R.id.tvPostContent);
        imgPostImage = findViewById(R.id.imgPostImage);
        btnLikePost = findViewById(R.id.btnLikePost);
        btnCommentCount = findViewById(R.id.btnCommentCount);
        btnSharePost = findViewById(R.id.btnSharePost);
        btnReportPost = findViewById(R.id.btnReportPost);
        tvLikesCount = findViewById(R.id.tvLikesCount);
        tvCommentsCount = findViewById(R.id.tvCommentsCount);
        tvSharesCount = findViewById(R.id.tvSharesCount);
        if (btnCommentCount != null) {
            btnCommentCount.setOnClickListener(v -> {
                if (etCommentInput != null) {
                    etCommentInput.requestFocus();
                }
            });
        }

        rvComments = findViewById(R.id.rvComments);
        layoutReplyingTo = findViewById(R.id.layoutReplyingTo);
        tvReplyingToUser = findViewById(R.id.tvReplyingToUser);
        ibCancelReply = findViewById(R.id.ibCancelReply);

        etCommentInput = findViewById(R.id.etCommentInput);
        if (etCommentInput != null) {
            etCommentInput.addTextChangedListener(new td.teladoum.baobab.utils.CapitalizeTextWatcher(etCommentInput));
        }
        btnSendComment = findViewById(R.id.btnSendComment);

        ibAttachImage = findViewById(R.id.ibAttachImage);
        layoutCommentImagePreview = findViewById(R.id.layoutCommentImagePreview);
        imgCommentImagePreview = findViewById(R.id.imgCommentImagePreview);
        ibCancelCommentImage = findViewById(R.id.ibCancelCommentImage);

        if (ibAttachImage != null) {
            ibAttachImage.setOnClickListener(v -> {
                Intent intent = new Intent(Intent.ACTION_PICK);
                intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
                commentGalleryLauncher.launch(intent);
            });
        }
        if (ibCancelCommentImage != null) {
            ibCancelCommentImage.setOnClickListener(v -> {
                selectedCommentImageUri = null;
                if (layoutCommentImagePreview != null) layoutCommentImagePreview.setVisibility(View.GONE);
            });
        }
    }

    /**
     * Configure le RecyclerView pour afficher les commentaires et les réponses
     * avec gestion des likes et des réponses imbriquées.
     */
    private void setupRecyclerView() {
        rvComments.setLayoutManager(new LinearLayoutManager(this));
        rvComments.setHasFixedSize(true);
        commentAdapter = new CommentAdapter(commentList, currentUserId, new CommentAdapter.OnCommentClickListener() {
            @Override
            public void onReplyClick(Comment comment) {
                setReplyMode(comment);
            }

            @Override
            public void onLikeClick(Comment comment) {
                commentRepository.toggleLikeComment(comment.getId(), currentUserId);
                loadComments();
            }

            @Override
            public void onReactionClick(Comment comment, String reactionType) {
                commentRepository.setCommentReaction(comment.getId(), currentUserId, reactionType);
                loadComments();
            }

            @Override
            public void onUserClick(Comment comment) {
                Intent intent = new Intent(CommenterActivity.this, UserPageActivity.class);
                intent.putExtra("user_id", comment.getUserId());
                startActivity(intent);
            }

            @Override
            public void onReportClick(Comment comment) {
                new AlertDialog.Builder(CommenterActivity.this)
                        .setTitle(R.string.dialog_title_report_comment)
                        .setMessage(R.string.dialog_msg_report_comment)
                        .setPositiveButton(R.string.btn_report, (dialog, which) -> {
                            boolean reported = commentRepository.reportComment(comment.getId(), currentUserId);
                            if (reported) {
                                Toasty.success(CommenterActivity.this, getString(R.string.comment_reported_success_toast), Toasty.LENGTH_SHORT).show();
                            } else {
                                Toasty.warning(CommenterActivity.this, getString(R.string.toast_report_error), Toasty.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }
        });
        rvComments.setAdapter(commentAdapter);
    }

    /**
     * Charge les détails complets de la publication parente (auteur, texte, médias, likes).
     */
    private void loadPostDetails() {
        List<Post> posts = postRepository.getAllPosts(currentUserId);
        for (Post p : posts) {
            if (p.getId() == postId) {
                currentPost = p;
                break;
            }
        }

        if (currentPost == null) {
            Toasty.error(this, getString(R.string.toast_post_not_found), Toasty.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvPostAuthorName.setText(currentPost.getAuthorName() != null ? currentPost.getAuthorName() : getString(R.string.default_user));
        tvPostTime.setText(formatTime(currentPost.getCreatedAt()));

        ImageUtils.loadProfileImage(this, currentPost.getAuthorProfileImage(), imgPostAuthorAvatar);

        View.OnClickListener postAuthorClickListener = v -> {
            Intent intent = new Intent(CommenterActivity.this, UserPageActivity.class);
            intent.putExtra("user_id", currentPost.getUserId());
            startActivity(intent);
        };
        imgPostAuthorAvatar.setOnClickListener(postAuthorClickListener);
        tvPostAuthorName.setOnClickListener(postAuthorClickListener);

        if (currentPost.getContent() != null && !currentPost.getContent().trim().isEmpty()) {
            tvPostContent.setVisibility(View.VISIBLE);
            tvPostContent.setText(currentPost.getContent());
        } else {
            tvPostContent.setVisibility(View.GONE);
        }

        java.util.List<String> imageList = currentPost.getImageList();
        if (imageList.isEmpty() && currentPost.getImagePath() != null && !currentPost.getImagePath().trim().isEmpty() && !currentPost.getImagePath().equalsIgnoreCase("null")) {
            imageList.add(currentPost.getImagePath().trim());
        }

        android.widget.HorizontalScrollView scrollMultiImages = findViewById(R.id.scrollMultiImages);
        LinearLayout layoutMultiImagesContainer = findViewById(R.id.layoutMultiImagesContainer);

        if (!imageList.isEmpty()) {
            imgPostImage.setVisibility(View.VISIBLE);
            if (selectedImageIndex >= imageList.size()) selectedImageIndex = 0;
            ImageUtils.loadFullImage(this, imageList.get(selectedImageIndex), imgPostImage);
            imgPostImage.setOnClickListener(v -> showImagePreviewDialog(currentPost));

            if (imageList.size() > 1) {
                if (scrollMultiImages != null) scrollMultiImages.setVisibility(View.VISIBLE);
                if (layoutMultiImagesContainer != null) {
                    layoutMultiImagesContainer.removeAllViews();
                    for (int i = 0; i < imageList.size(); i++) {
                        final int index = i;
                        ImageView thumb = new ImageView(this);
                        int sizePx = (int) (60 * getResources().getDisplayMetrics().density);
                        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(sizePx, sizePx);
                        params.setMargins(0, 0, 8, 0);
                        thumb.setLayoutParams(params);
                        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        ImageUtils.loadPostImage(this, imageList.get(i), thumb);

                        thumb.setAlpha(i == selectedImageIndex ? 1.0f : 0.6f);

                        thumb.setOnClickListener(v -> {
                            selectedImageIndex = index;
                            ImageUtils.loadFullImage(this, imageList.get(selectedImageIndex), imgPostImage);
                            for (int j = 0; j < layoutMultiImagesContainer.getChildCount(); j++) {
                                View child = layoutMultiImagesContainer.getChildAt(j);
                                child.setAlpha(j == selectedImageIndex ? 1.0f : 0.6f);
                            }
                            loadComments();
                        });

                        layoutMultiImagesContainer.addView(thumb);
                    }
                }
            } else {
                if (scrollMultiImages != null) scrollMultiImages.setVisibility(View.GONE);
            }
        } else {
            imgPostImage.setVisibility(View.GONE);
            if (scrollMultiImages != null) scrollMultiImages.setVisibility(View.GONE);
            imgPostImage.setOnClickListener(null);
        }

        updateLikeButtonState();
    }

    /**
     * Met à jour l'état et le compteur du bouton "J'aime" / réactions du post.
     */
    private void updateLikeButtonState() {
        if (currentPost != null) {
            String reaction = currentPost.getUserReactionType();
            if ("LOVE".equalsIgnoreCase(reaction)) {
                btnLikePost.setText("❤️ J'adore (" + currentPost.getLikesCount() + ")");
                btnLikePost.setTextColor(Color.RED);
            } else if ("HAHA".equalsIgnoreCase(reaction)) {
                btnLikePost.setText("😆 Haha (" + currentPost.getLikesCount() + ")");
                btnLikePost.setTextColor(ContextCompat.getColor(this, R.color.color_orange_reaction));
            } else if ("WOW".equalsIgnoreCase(reaction)) {
                btnLikePost.setText("😮 Wouah (" + currentPost.getLikesCount() + ")");
                btnLikePost.setTextColor(ContextCompat.getColor(this, R.color.text_color_bleu));
            } else if ("SAD".equalsIgnoreCase(reaction)) {
                btnLikePost.setText("😢 Triste (" + currentPost.getLikesCount() + ")");
                btnLikePost.setTextColor(ContextCompat.getColor(this, R.color.color_purple_reaction));
            } else if ("ANGRY".equalsIgnoreCase(reaction)) {
                btnLikePost.setText("😡 En colère (" + currentPost.getLikesCount() + ")");
                btnLikePost.setTextColor(Color.RED);
            } else if ("LIKE".equalsIgnoreCase(reaction) || currentPost.isLikedByCurrentUser()) {
                btnLikePost.setText("👍 J'aime (" + currentPost.getLikesCount() + ")");
                btnLikePost.setTextColor(ContextCompat.getColor(this, R.color.text_color_bleu));
            } else {
                btnLikePost.setText("🤍 J'aime (" + currentPost.getLikesCount() + ")");
                btnLikePost.setTextColor(Color.GRAY);
            }

            if (tvLikesCount != null) {
                tvLikesCount.setText(currentPost.getLikesCount() + " j'aime");
            }
            if (tvCommentsCount != null) {
                int totalComments = CommentRepository.getCommentsCountForPost(postId);
                tvCommentsCount.setText(totalComments + " commentaires");
            }
            if (tvSharesCount != null) {
                tvSharesCount.setText(currentPost.getSharesCount() + " partages");
            }
        }
    }

    /**
     * Affiche le popup de sélection des réactions émojis pour la publication.
     */
    private void showReactionPopup() {
        if (currentPost == null) return;

        String[] reactions = new String[]{
                getString(R.string.adapter_reaction_like),
                getString(R.string.adapter_reaction_love),
                getString(R.string.adapter_reaction_haha),
                getString(R.string.adapter_reaction_wow),
                getString(R.string.adapter_reaction_sad),
                getString(R.string.adapter_reaction_angry),
                getString(R.string.reaction_remove)
        };

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_react_to_post))
                .setItems(reactions, (dialog, which) -> {
                    String selectedType = null;
                    switch (which) {
                        case 0: selectedType = "LIKE"; break;
                        case 1: selectedType = "LOVE"; break;
                        case 2: selectedType = "HAHA"; break;
                        case 3: selectedType = "WOW"; break;
                        case 4: selectedType = "SAD"; break;
                        case 5: selectedType = "ANGRY"; break;
                        case 6: selectedType = null; break;
                    }
                    applyReaction(selectedType);
                })
                .show();
    }

    /**
     * Applique ou met à jour la réaction émoji sélectionnée sur la publication.
     */
    private void applyReaction(String reactionType) {
        if (currentPost == null) return;
        if (reactionType == null) {
            if (currentPost.isLikedByCurrentUser()) {
                postRepository.toggleLikePost(postId, currentUserId);
            }
            currentPost.setUserReactionType(null);
        } else {
            if (!currentPost.isLikedByCurrentUser()) {
                postRepository.toggleLikePost(postId, currentUserId);
            }
            postRepository.setPostReaction(postId, currentUserId, reactionType);
            currentPost.setUserReactionType(reactionType);
        }
        loadPostDetails();
    }

    /**
     * Affiche un aperçu plein écran de l'image de la publication.
     */
    private void showImagePreviewDialog(Post post) {
        if (post == null || post.getImagePath() == null || post.getImagePath().trim().isEmpty())
            return;

        View dialogView = android.view.LayoutInflater.from(this).inflate(R.layout.dialog_image_preview, null);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);
        ImageButton ibShare = dialogView.findViewById(R.id.ibSharePreview);
        ImageButton ibDownload = dialogView.findViewById(R.id.ibDownloadPreview);
        if (ibClose != null) ibClose.bringToFront();
        if (ibShare != null) {
            ibShare.bringToFront();
            ibShare.setOnClickListener(v -> {
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, "Regarde cette image sur BaobabTD : " + post.getImagePath());
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
            });
        }
        if (ibDownload != null) {
            ibDownload.bringToFront();
            ibDownload.setOnClickListener(v -> ImageUtils.downloadImageToGallery(this, post.getImagePath()));
        }

        View layoutPreviewBottom = dialogView.findViewById(R.id.layoutPreviewBottom);
        TextView tvPreviewAuthorName = dialogView.findViewById(R.id.tvPreviewAuthorName);
        TextView tvPreviewStats = dialogView.findViewById(R.id.tvPreviewStats);
        TextView tvPreviewReaction = dialogView.findViewById(R.id.tvPreviewReaction);

        View layoutPreviewPostActions = dialogView.findViewById(R.id.layoutPreviewPostActions);
        if (layoutPreviewPostActions != null) layoutPreviewPostActions.setVisibility(View.VISIBLE);

        Button btnLikePreview = dialogView.findViewById(R.id.btnLikePreview);
        Button btnCommentPreview = dialogView.findViewById(R.id.btnCommentPreview);
        Button btnSharePreviewAction = dialogView.findViewById(R.id.btnSharePreviewAction);

        if (btnLikePreview != null) {
            btnLikePreview.setText(post.isLikedByCurrentUser() ? getString(R.string.btn_liked) : getString(R.string.btn_like_action));
            btnLikePreview.setOnClickListener(v -> {
                postRepository.toggleLikePost(post.getId(), currentUserId);
                Toasty.success(this, getString(R.string.toast_reaction_updated), android.widget.Toast.LENGTH_SHORT).show();
                loadPostDetails();
            });
        }

        if (btnSharePreviewAction != null) {
            btnSharePreviewAction.setOnClickListener(v -> {
                postRepository.recordPostShare(post.getId(), currentUserId);
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, getString(R.string.share_post_text_format, post.getAuthorName(), post.getContent() != null ? post.getContent() : ""));
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
            });
        }

        java.util.List<String> imageList = post.getImageList();
        String previewImagePath = !imageList.isEmpty() ? imageList.get(0) : post.getImagePath();
        ImageUtils.loadFullImage(this, previewImagePath, imgEnlarged);
        if (imgEnlarged != null) {
            ImageUtils.enablePinchToZoom(imgEnlarged);
        }

        if (layoutPreviewBottom != null) {
            layoutPreviewBottom.setVisibility(View.VISIBLE);

            if (tvPreviewAuthorName != null) {
                if (post.getAuthorName() != null && !post.getAuthorName().isEmpty()) {
                    tvPreviewAuthorName.setVisibility(View.VISIBLE);
                    tvPreviewAuthorName.setText(post.getAuthorName());
                } else {
                    tvPreviewAuthorName.setVisibility(View.GONE);
                }
            }

            if (tvPreviewStats != null) {
                String stats = "👍 " + post.getLikesCount() + "    💬 " + post.getCommentsCount() + "    ↪️ " + post.getSharesCount();
                tvPreviewStats.setText(stats);
            }

            if (tvPreviewReaction != null) {
                String reaction = post.getUserReactionType();
                String emoji = null;
                int tintColor = ContextCompat.getColor(this, R.color.text_color_bleu);

                if ("LOVE".equalsIgnoreCase(reaction)) {
                    emoji = "❤️";
                    tintColor = android.graphics.Color.RED;
                } else if ("HAHA".equalsIgnoreCase(reaction)) {
                    emoji = "😆";
                    tintColor = ContextCompat.getColor(this, R.color.color_orange_reaction);
                } else if ("WOW".equalsIgnoreCase(reaction)) {
                    emoji = "😮";
                    tintColor = ContextCompat.getColor(this, R.color.text_color_bleu);
                } else if ("SAD".equalsIgnoreCase(reaction)) {
                    emoji = "😢";
                    tintColor = ContextCompat.getColor(this, R.color.color_purple_reaction);
                } else if ("ANGRY".equalsIgnoreCase(reaction)) {
                    emoji = "😡";
                    tintColor = android.graphics.Color.RED;
                } else if ("LIKE".equalsIgnoreCase(reaction) || post.isLikedByCurrentUser()) {
                    emoji = "👍";
                    tintColor = ContextCompat.getColor(this, R.color.text_color_bleu);
                }

                if (emoji != null) {
                    tvPreviewReaction.setVisibility(View.VISIBLE);
                    tvPreviewReaction.setText(emoji);
                    tvPreviewReaction.setBackgroundTintList(android.content.res.ColorStateList.valueOf(tintColor));
                } else {
                    tvPreviewReaction.setVisibility(View.GONE);
                }
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(dialog));
        }

        if (btnCommentPreview != null) {
            btnCommentPreview.setText(getString(R.string.btn_comment_count, post.getCommentsCount()));
            btnCommentPreview.setOnClickListener(v -> DialogUtils.safeDismiss(dialog));
        }

        dialog.show();
    }

    private void showImagePreviewDialog(String imagePath) {
        if (imagePath == null || imagePath.trim().isEmpty()) return;

        View dialogView = android.view.LayoutInflater.from(this).inflate(R.layout.dialog_image_preview, null);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);
        ImageButton ibDownload = dialogView.findViewById(R.id.ibDownloadPreview);
        if (ibDownload != null) {
            ibDownload.bringToFront();
            ibDownload.setOnClickListener(v -> ImageUtils.downloadImageToGallery(this, imagePath));
        }
        View layoutPreviewBottom = dialogView.findViewById(R.id.layoutPreviewBottom);
        if (layoutPreviewBottom != null) {
            layoutPreviewBottom.setVisibility(View.GONE);
        }

        ImageUtils.loadFullImage(this, imagePath, imgEnlarged);
        if (imgEnlarged != null) {
            ImageUtils.enablePinchToZoom(imgEnlarged);
        }

        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(dialog));
        }

        dialog.show();
    }

    /**
     * Charge et synchronise les commentaires de la publication depuis la base de données.
     */
    private void loadComments() {
        List<Comment> newComments = commentRepository.getCommentsForImage(postId, selectedImageIndex, currentUserId);
        commentAdapter.updateComments(newComments);
        int totalComments = CommentRepository.getCommentsCountForPost(postId);
        if (btnCommentCount != null) {
            btnCommentCount.setText("💬 " + totalComments + " (Photo " + (selectedImageIndex + 1) + ")");
        }
        if (tvCommentsCount != null) {
            tvCommentsCount.setText(totalComments + " commentaires");
        }

        commentRepository.loadCommentsFromCloud(postId, () -> {
            List<Comment> cloudComments = commentRepository.getCommentsForImage(postId, selectedImageIndex, currentUserId);
            commentAdapter.updateComments(cloudComments);
            int totalCloud = CommentRepository.getCommentsCountForPost(postId);
            if (btnCommentCount != null) {
                btnCommentCount.setText("💬 " + totalCloud + " (Photo " + (selectedImageIndex + 1) + ")");
            }
            if (tvCommentsCount != null) {
                tvCommentsCount.setText(totalCloud + " commentaires");
            }
        });
    }

    private void setReplyMode(Comment comment) {
        replyingToCommentId = comment.getId();
        tvReplyingToUser.setText(getString(R.string.replying_to_format, comment.getAuthorName()));
        layoutReplyingTo.setVisibility(View.VISIBLE);
        etCommentInput.requestFocus();
    }

    private void cancelReplyMode() {
        replyingToCommentId = null;
        layoutReplyingTo.setVisibility(View.GONE);
    }

    private boolean isShowingMentionDialog = false;

    /**
     * Configure l'écouteur de saisie pour détecter le caractère '@' et suggérer des mentions.
     */
    private void setupMentionWatcher() {
        etCommentInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                int cursor = etCommentInput.getSelectionStart();
                if (cursor > 0 && s.length() >= cursor) {
                    String sub = s.subSequence(0, cursor).toString();
                    int lastAtIndex = sub.lastIndexOf('@');
                    if (lastAtIndex != -1) {
                        if (lastAtIndex == 0 || sub.charAt(lastAtIndex - 1) == ' ' || sub.charAt(lastAtIndex - 1) == '\n') {
                            String query = sub.substring(lastAtIndex + 1).trim();
                            if (!query.contains(" ") && query.length() >= 0) {
                                showMentionSuggestions(query, lastAtIndex);
                            }
                        }
                    }
                }
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });
    }

    /**
     * Affiche la liste des suggestions d'utilisateurs lors de la saisie d'une mention (@).
     */
    private void showMentionSuggestions(String query, int atIndex) {
        if (isShowingMentionDialog) return;
        List<User> allUsers = userRepository.getAllUsers();
        List<User> matches = new ArrayList<>();
        String qLower = query.toLowerCase(Locale.getDefault());
        for (User u : allUsers) {
            if (u.getId() != currentUserId) {
                String name = u.getName() != null ? u.getName().toLowerCase(Locale.getDefault()) : "";
                String email = u.getEmail() != null ? u.getEmail().toLowerCase(Locale.getDefault()) : "";
                if (qLower.isEmpty() || name.contains(qLower) || email.contains(qLower)) {
                    matches.add(u);
                }
            }
        }

        if (matches.isEmpty()) return;

        isShowingMentionDialog = true;
        CharSequence[] names = new CharSequence[matches.size()];
        for (int i = 0; i < matches.size(); i++) {
            User u = matches.get(i);
            String uName = u.getName() != null ? u.getName() : u.getEmail();
            names[i] = ImageUtils.formatNameWithVerifiedBadge(this, uName, u.isVerified());
        }

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_tag_user))
                .setItems(names, (dialog, which) -> {
                    isShowingMentionDialog = false;
                    User chosen = matches.get(which);
                    String chosenName = chosen.getName() != null ? chosen.getName() : getString(R.string.default_user);

                    android.text.Editable editable = etCommentInput.getText();
                    int cursor = etCommentInput.getSelectionStart();
                    if (editable != null && cursor >= atIndex) {
                        editable.replace(atIndex, cursor, chosenName + " ");
                    }
                })
                .setOnDismissListener(dialog -> isShowingMentionDialog = false)
                .show();
    }

    private void parseAndNotifyMentions(String commentContent, int postId) {
        if (commentContent == null) return;
        List<User> allUsers = userRepository.getAllUsers();
        User currentUser = userRepository.getUserById(currentUserId);
        String currentUserName = currentUser != null && currentUser.getName() != null ? currentUser.getName() : getString(R.string.default_someone);

        for (User u : allUsers) {
            String name = u.getName();
            if (name != null && !name.trim().isEmpty()) {
                if (commentContent.contains(name)) {
                    if (u.getId() != currentUserId) {
                        String shortContent = commentContent.length() > 50 ? commentContent.substring(0, 50) + "..." : commentContent;
                        notificationRepository.addNotification(
                                u.getId(),
                                currentUserId,
                                "COMMENT_MENTION",
                                "POST",
                                postId,
                                getString(R.string.comment_mention_notification_format, currentUserName, shortContent)
                        );
                    }
                }
            }
        }
    }

    /**
     * Valide et soumet un nouveau commentaire (texte et/ou image éventuelle).
     */
    private void submitComment() {
        String content = etCommentInput.getText().toString().trim();
        if (content.isEmpty() && selectedCommentImageUri == null) {
            Toasty.warning(this, getString(R.string.toast_enter_comment), Toasty.LENGTH_SHORT).show();
            return;
        }

        if (selectedCommentImageUri != null) {
            String base64Image = ImageUtils.uriToBase64(this, selectedCommentImageUri);
            finalizeCommentSubmission(content, base64Image);
        } else {
            finalizeCommentSubmission(content, null);
        }
    }

    /**
     * Finalise et enregistre la soumission d'un commentaire avec son image éventuelle.
     */
    private void finalizeCommentSubmission(String content, String imagePath) {
        boolean success = commentRepository.addComment(postId, replyingToCommentId, currentUserId, content, imagePath, selectedImageIndex);
        if (success) {
            parseAndNotifyMentions(content, postId);
            if (!PostRepository.isNetworkAvailable(this)) {
                Toasty.warning(this, getString(R.string.offline_comment_saved_toast), Toasty.LENGTH_SHORT).show();
            } else {
                Toasty.success(this, getString(R.string.toast_comment_added), Toasty.LENGTH_SHORT).show();
            }
            etCommentInput.setText("");
            selectedCommentImageUri = null;
            if (layoutCommentImagePreview != null) layoutCommentImagePreview.setVisibility(View.GONE);
            cancelReplyMode();
            loadComments();
            if (rvComments != null) {
                rvComments.scrollToPosition(0);
            }
        } else {
            Toasty.error(this, getString(R.string.toast_comment_add_error), Toasty.LENGTH_SHORT).show();
        }
    }

    /**
     * Permet de partager la publication parente vers d'autres applications.
     */
    private void sharePost() {
        if (currentPost == null) return;

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        String shareText = getString(R.string.share_post_text_format, currentPost.getAuthorName(), currentPost.getContent() != null ? currentPost.getContent() : "");
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareText);
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
    }

    /**
     * Affiche la boîte de dialogue pour signaler une publication inappropriée.
     */
    private void showReportDialog() {
        EditText etReason = new EditText(this);
        etReason.setHint(getString(R.string.report_reason_hint_commenter));

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.report_post_title))
                .setView(etReason)
                .setPositiveButton(getString(R.string.report_btn), (dialog, which) -> {
                    String reason = etReason.getText().toString().trim();
                    boolean reported = commentRepository.reportPost(postId, currentUserId, reason);
                    if (reported) {
                        Toasty.success(this, getString(R.string.toast_post_reported), Toasty.LENGTH_SHORT).show();
                    } else {
                        Toasty.warning(this, getString(R.string.toast_report_error), Toasty.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private String formatTime(String dateTime) {
        try {
            if (dateTime == null || dateTime.trim().isEmpty()) return getString(R.string.time_just_now);
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = inputFormat.parse(dateTime);
            if (date == null) return getString(R.string.time_just_now);

            SimpleDateFormat outputFormat = new SimpleDateFormat("dd/MM à HH:mm", Locale.getDefault());
            return outputFormat.format(date);
        } catch (Exception e) {
            return getString(R.string.time_just_now);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}

