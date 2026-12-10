package td.teladoum.baobab.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.canhub.cropper.CropImageContract;
import com.canhub.cropper.CropImageContractOptions;
import com.canhub.cropper.CropImageOptions;
import com.canhub.cropper.CropImageView;

import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.PostAdapter;
import td.teladoum.baobab.adapters.UserPhotosAdapter;
import td.teladoum.baobab.helpers.DialogUtils;
import td.teladoum.baobab.models.Post;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.FriendRepository;
import td.teladoum.baobab.repositories.PostRepository;
import td.teladoum.baobab.repositories.StoryRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.ImageUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * PagePersonnelleActivity : Page personnelle réservée à l'utilisateur connecté.
 * Fait office de récapitulatif complet (style profil Facebook) de toutes ses publications,
 * statistiques, informations de profil, tableau de bord et galerie photos.
 */
public class PersonnellePageActivity extends AppCompatActivity {

    private ImageView imgPersonalCover, imgPersonalAvatar, imgPersonalPostAvatar, imgPersonalPostImageIcon;
    private TextView tvProfileUserName, tvPersonalBadge, tvPersonalBio, tvPersonalStatsSummary;
    private TextView tvPersonalLocation, tvPersonalProfession, tvPersonalEmail, tvPersonalPhone;
    private TextView tvPersonalQuoiDeNeuf;
    private TextView tabAll, tabReels, tabPhotos, tabEvents;
    private RecyclerView rvPersonalPosts;
    private NestedScrollView scrollPagePersonnelle;

    private UserRepository userRepository;
    private PostRepository postRepository;
    private FriendRepository friendRepository;
    private SessionManager sessionManager;

    private PostAdapter postAdapter;
    private final List<Post> personalPostsList = new ArrayList<>();
    private int currentUserId;
    private int friendsCountGlobal = 0;
    private int postsCountGlobal = 0;

    private Uri pendingSelectedImageUri;
    private AlertDialog activeCreatePostDialog;
    private AlertDialog activeImageDialog;
    private ImageView imgCreatePostPreviewDialog;
    private FrameLayout framePostImagePreviewDialog;

    private final ActivityResultLauncher<CropImageContractOptions> postImagePickerLauncher =
            registerForActivityResult(new CropImageContract(), (CropImageView.CropResult result) -> {
                if (result.isSuccessful()) {
                    Uri uri = result.getUriContent();
                    if (uri != null) {
                        pendingSelectedImageUri = uri;
                        if (activeCreatePostDialog != null && activeCreatePostDialog.isShowing()) {
                            if (imgCreatePostPreviewDialog != null && framePostImagePreviewDialog != null) {
                                imgCreatePostPreviewDialog.setImageURI(uri);
                                framePostImagePreviewDialog.setVisibility(View.VISIBLE);
                            }
                        } else {
                            showCreatePostDialog(uri);
                        }
                    }
                } else if (result.getError() != null) {
                    Toasty.error(this, getString(R.string.toast_crop_error), Toasty.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<CropImageContractOptions> coverImagePickerLauncher =
            registerForActivityResult(new CropImageContract(), (CropImageView.CropResult result) -> {
                if (result.isSuccessful()) {
                    Uri uri = result.getUriContent();
                    if (uri != null) {
                        String savedPath = ImageUtils.saveImageToInternalStorage(this, uri);
                        if (savedPath != null) {
                            userRepository.updateUserCoverImage(currentUserId, savedPath);
                            Toasty.success(this, getString(R.string.profile_cover_updated), Toasty.LENGTH_SHORT).show();
                            loadUserDataAndPosts();
                        }
                    }
                } else if (result.getError() != null) {
                    Toasty.error(this, getString(R.string.toast_crop_error), Toasty.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<CropImageContractOptions> profileImagePickerLauncher =
            registerForActivityResult(new CropImageContract(), (CropImageView.CropResult result) -> {
                if (result.isSuccessful()) {
                    Uri uri = result.getUriContent();
                    if (uri != null) {
                        String savedPath = ImageUtils.saveImageToInternalStorage(this, uri);
                        if (savedPath != null) {
                            userRepository.updateUserProfileImage(currentUserId, savedPath);
                            Toasty.success(this, getString(R.string.profile_avatar_updated), Toasty.LENGTH_SHORT).show();
                            loadUserDataAndPosts();
                        }
                    }
                } else if (result.getError() != null) {
                    Toasty.error(this, getString(R.string.toast_crop_error), Toasty.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> directPostGalleryLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.crop_image_title);
                        postImagePickerLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });

    private final ActivityResultLauncher<Intent> directProfileGalleryLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.crop_photo_title);
                        profileImagePickerLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });

    private final ActivityResultLauncher<Intent> directCoverGalleryLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        CropImageOptions options = ImageUtils.getDefaultCropImageOptions();
                        options.activityTitle = getString(R.string.crop_photo_title);
                        coverImagePickerLauncher.launch(new CropImageContractOptions(uri, options));
                    }
                }
            });

    private void launchPostImageCropper() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        directPostGalleryLauncher.launch(intent);
    }

    private void launchProfileImageCropper() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        directProfileGalleryLauncher.launch(intent);
    }

    private void launchCoverImageCropper() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
        intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        directCoverGalleryLauncher.launch(intent);
    }

    /**
     * Point d'entrée de la page personnelle : initialisation des vues,
     * gestion de la couverture, de l'avatar et des publications personnelles.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_page_personnelle);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarPagePersonnelle);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.title_personal_page);
        }

        userRepository = new UserRepository(this);
        postRepository = new PostRepository(this);
        friendRepository = new FriendRepository(this);
        sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();

        initViews();
        loadUserDataAndPosts();
    }

    /**
     * Initialise et lie les vues graphiques de la page personnelle
     * (couverture, avatar, onglets, boutons, RecyclerView).
     */
    private void initViews() {
        imgPersonalCover = findViewById(R.id.imgPersonalCover);
        imgPersonalAvatar = findViewById(R.id.imgPersonalAvatar);
        tvProfileUserName = findViewById(R.id.tvProfileUserName);
        if (tvProfileUserName != null) {
            tvProfileUserName.setOnClickListener(v -> {
                Intent intent = new Intent(PersonnellePageActivity.this, PersonnelProfilActivity.class);
                startActivity(intent);
            });
        }
        tvPersonalBio = findViewById(R.id.tvPersonalBio);
        tvPersonalBadge = findViewById(R.id.tvPersonalBadge);
        tvPersonalStatsSummary = findViewById(R.id.tvPersonalStatsSummary);
        tvPersonalLocation = findViewById(R.id.tvPersonalLocation);
        tvPersonalProfession = findViewById(R.id.tvPersonalProfession);
        tvPersonalEmail = findViewById(R.id.tvPersonalEmail);
        tvPersonalPhone = findViewById(R.id.tvPersonalPhone);
        scrollPagePersonnelle = findViewById(R.id.scrollPagePersonnelle);

        imgPersonalPostAvatar = findViewById(R.id.imgPersonalPostAvatar);
        tvPersonalQuoiDeNeuf = findViewById(R.id.tvPersonalQuoiDeNeuf);
        imgPersonalPostImageIcon = findViewById(R.id.imgPersonalPostImageIcon);

        tabAll = findViewById(R.id.tabAll);
        tabReels = findViewById(R.id.tabReels);
        tabPhotos = findViewById(R.id.tabPhotos);
        tabEvents = findViewById(R.id.tabEvents);

        ImageButton btnChangeCover = findViewById(R.id.btnChangeCover);
        ImageButton btnChangeAvatar = findViewById(R.id.btnChangeAvatar);

        Button btnPersonalEdit = findViewById(R.id.btnPersonalEdit);
        Button btnPersonalDashboard = findViewById(R.id.btnPersonalDashboard);
        Button btnPersonalAddStory = findViewById(R.id.btnPersonalAddStory);
        postAdapter = new PostAdapter(personalPostsList, currentUserId, new PostAdapter.OnPostClickListener() {
            @Override
            public void onLikeClick(Post post) {
                postRepository.toggleLikePost(post.getId(), currentUserId);
                loadUserDataAndPosts();
            }

            @Override
            public void onReactionClick(Post post, String reactionType) {
                postRepository.setPostReaction(post.getId(), currentUserId, reactionType);
                loadUserDataAndPosts();
            }

            @Override
            public void onCommentClick(Post post) {
                Intent intent = new Intent(PersonnellePageActivity.this, CommenterActivity.class);
                intent.putExtra("post_id", post.getId());
                startActivity(intent);
            }

            @Override
            public void onShareClick(Post post) {
                postRepository.recordPostShare(post.getId(), currentUserId);
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, getString(R.string.share_post_text_format, post.getAuthorName(), post.getContent() != null ? post.getContent() : ""));
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
                loadUserDataAndPosts();
            }

            @Override
            public void onReportClick(Post post) {
                final EditText etReason = new EditText(PersonnellePageActivity.this);
                etReason.setHint(getString(R.string.report_reason_hint));
                new AlertDialog.Builder(PersonnellePageActivity.this)
                        .setTitle(getString(R.string.report_post_title))
                        .setView(etReason)
                        .setPositiveButton(getString(R.string.report_btn), (dialog, which) -> {
                            String reason = etReason.getText().toString().trim();
                            if (postRepository.reportPost(post.getId(), currentUserId, reason)) {
                                Toasty.success(PersonnellePageActivity.this, getString(R.string.toast_post_reported), Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }

            @Override
            public void onEditClick(Post post) {
                showEditPostDialog(post);
            }

            @Override
            public void onDeleteClick(Post post) {
                showDeletePostDialog(post);
            }

            @Override
            public void onImageClick(String imagePath) {
                showImagePreviewDialog(imagePath);
            }

            @Override
            public void onImageClick(Post post) {
                showImagePreviewDialog(post);
            }

            @Override
            public void onVideoClick(String videoPath) {
                Toasty.info(PersonnellePageActivity.this, getString(R.string.video_prefix) + videoPath, Toasty.LENGTH_SHORT).show();
            }
        });

        rvPersonalPosts = findViewById(R.id.rvPersonalPosts);
        if (rvPersonalPosts != null) {
            rvPersonalPosts.setLayoutManager(new LinearLayoutManager(this));
            rvPersonalPosts.setHasFixedSize(true);
            rvPersonalPosts.setAdapter(postAdapter);
        }

        if (btnChangeCover != null) {
            btnChangeCover.setOnClickListener(v -> launchCoverImageCropper());
        }
        if (btnChangeAvatar != null) {
            btnChangeAvatar.setOnClickListener(v -> launchProfileImageCropper());
        }

        btnPersonalEdit.setOnClickListener(v -> startActivity(new Intent(PersonnellePageActivity.this, Mise_a_jour_Activity.class)));
        btnPersonalDashboard.setOnClickListener(v -> showDashboardDialog());
        btnPersonalAddStory.setOnClickListener(v -> {
            Toasty.info(PersonnellePageActivity.this, getString(R.string.profile_add_story_redirect), Toast.LENGTH_SHORT).show();
            startActivity(new Intent(PersonnellePageActivity.this, AcceuilActivity.class));
        });



        // Profile Avatar & Cover Image clicks
        imgPersonalAvatar.setOnClickListener(v -> showProfilePhotoOptions());
        imgPersonalCover.setOnClickListener(v -> showCoverPhotoOptions());

        // Stats summary click (Redirection vers AmiActivity ou défilement publications)
        tvPersonalStatsSummary.setOnClickListener(v -> {
            String[] options = new String[]{getString(R.string.profile_view_friends_format, friendsCountGlobal), getString(R.string.profile_view_posts_format, postsCountGlobal)};
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.profile_stats_title))
                    .setItems(options, (dialog, which) -> {
                        if (which == 0) {
                            startActivity(new Intent(PersonnellePageActivity.this, AmiActivity.class));
                        } else if (which == 1) {
                            if (scrollPagePersonnelle != null && rvPersonalPosts != null) {
                                scrollPagePersonnelle.post(() -> scrollPagePersonnelle.smoothScrollTo(0, rvPersonalPosts.getTop()));
                            }
                        }
                    })
                    .show();
        });

        // Quoi de neuf listeners
        if (tvPersonalQuoiDeNeuf != null) {
            tvPersonalQuoiDeNeuf.setOnClickListener(v -> showCreatePostDialog(null));
        }
        if (imgPersonalPostAvatar != null) {
            imgPersonalPostAvatar.setOnClickListener(v -> showCreatePostDialog(null));
        }
        if (imgPersonalPostImageIcon != null) {
            imgPersonalPostImageIcon.setOnClickListener(v -> launchPostImageCropper());
        }

        // Tabs listeners
        if (tabPhotos != null) {
            tabPhotos.setOnClickListener(v -> showUserPhotosDialog());
        }
        if (tabReels != null) {
            tabReels.setOnClickListener(v -> Toasty.info(PersonnellePageActivity.this, getString(R.string.profile_reels_info), Toasty.LENGTH_SHORT).show());
        }
        if (tabEvents != null) {
            tabEvents.setOnClickListener(v -> Toasty.info(PersonnellePageActivity.this, getString(R.string.profile_events_info), Toasty.LENGTH_SHORT).show());
        }
        if (tabAll != null) {
            tabAll.setOnClickListener(v -> loadUserDataAndPosts());
        }
    }

    /**
     * Charge les données personnelles de l'utilisateur ainsi que ses publications et statistiques.
     */
    private void loadUserDataAndPosts() {
        User user = userRepository.getUserById(currentUserId);
        if (user != null) {
            String lName = user.getLastName();
            String fName = user.getFirstName();
            if (lName == null || lName.equalsIgnoreCase("null")) lName = "";
            if (fName == null || fName.equalsIgnoreCase("null")) fName = "";

            String displayName = (lName + " " + fName).trim();
            if (displayName.isEmpty() || displayName.equalsIgnoreCase("null null") || displayName.equalsIgnoreCase("null")) {
                displayName = (user.getName() != null && !user.getName().equalsIgnoreCase("null") && !user.getName().equalsIgnoreCase("null null"))
                        ? user.getName()
                        : (sessionManager.getName() != null ? sessionManager.getName() : "Utilisateur");
            }
            tvProfileUserName.setText(displayName);
            if (tvPersonalBadge != null) {
                tvPersonalBadge.setVisibility(user.isVerified() ? View.VISIBLE : View.GONE);
            }

            String bio = user.getBio() != null && !user.getBio().trim().isEmpty() ? user.getBio() : getString(R.string.profile_default_bio);
            tvPersonalBio.setText(bio);

            String city = user.getCity() != null && !user.getCity().trim().isEmpty() ? user.getCity() : "N'Djamena";
            tvPersonalLocation.setText(getString(R.string.lives_in_format, city));

            String prof = user.getProfession() != null && !user.getProfession().trim().isEmpty() ? user.getProfession() : getString(R.string.profile_not_specified);
            tvPersonalProfession.setText(getString(R.string.profession_format, prof));

            String email = user.getEmail() != null && !user.getEmail().trim().isEmpty() ? user.getEmail() : getString(R.string.profile_not_specified);
            tvPersonalEmail.setText(getString(R.string.email_format, email));

            String phone = user.getPhone() != null && !user.getPhone().trim().isEmpty() ? user.getPhone() : getString(R.string.profile_not_specified);
            tvPersonalPhone.setText(getString(R.string.phone_format, phone));

            // Profile photo
            ImageUtils.loadProfileImage(this, user.getProfileImage(), imgPersonalAvatar);

            // Profile photo on Quoi de neuf box
            if (imgPersonalPostAvatar != null) {
                ImageUtils.loadProfileImage(this, user.getProfileImage(), imgPersonalPostAvatar);
            }

            if (user.getCoverImage() != null && !user.getCoverImage().trim().isEmpty()) {
                ImageUtils.loadFullImage(this, user.getCoverImage(), imgPersonalCover);
            } else {
                imgPersonalCover.setBackgroundColor(ContextCompat.getColor(this, R.color.colorPrimary));
            }
        } else {
            tvProfileUserName.setText(sessionManager.getName() != null ? sessionManager.getName() : getString(R.string.default_user_name));
            if (tvPersonalBadge != null) {
                tvPersonalBadge.setVisibility(View.GONE);
            }
            tvPersonalEmail.setText(getString(R.string.email_format, sessionManager.getEmail()));
            tvPersonalPhone.setText(R.string.phone_not_specified);
            tvPersonalLocation.setText(R.string.lives_in_ndjamena);
            tvPersonalProfession.setText(R.string.profession_not_specified);
        }

        StoryRepository storyRepo = new StoryRepository(this);
        List<td.teladoum.baobab.models.Story> recentStories = storyRepo.getRecentStories();
        boolean activeStoryFound = false;
        for (td.teladoum.baobab.models.Story s : recentStories) {
            if (s.getUserId() == currentUserId) {
                activeStoryFound = true;
                break;
            }
        }
        if (activeStoryFound) {
            imgPersonalAvatar.setBackgroundResource(R.drawable.story_border);
            imgPersonalAvatar.setPadding(6, 6, 6, 6);
        } else {
            imgPersonalAvatar.setBackgroundResource(android.R.color.white);
            imgPersonalAvatar.setPadding(0, 0, 0, 0);
        }

        List<Post> posts = postRepository.getPostsByUserId(currentUserId, currentUserId);
        personalPostsList.clear();
        personalPostsList.addAll(posts);
        postAdapter.notifyDataSetChanged();

        friendsCountGlobal = friendRepository.getFriendsList(currentUserId, null).size();
        postsCountGlobal = posts.size();
        tvPersonalStatsSummary.setText(getString(R.string.profile_stats_summary_format, friendsCountGlobal, postsCountGlobal));

        PostRepository.loadAllPostsFromCloud(this, () -> {
            if (isFinishing() || isDestroyed()) return;
            List<Post> cloudPosts = postRepository.getPostsByUserId(currentUserId, currentUserId);
            personalPostsList.clear();
            personalPostsList.addAll(cloudPosts);
            postAdapter.notifyDataSetChanged();
            friendsCountGlobal = friendRepository.getFriendsList(currentUserId, null).size();
            postsCountGlobal = cloudPosts.size();
            tvPersonalStatsSummary.setText(friendsCountGlobal + " ami(e)s • " + postsCountGlobal + " publications");
            PersonnellePageActivity.this.loadFriendsPreview();
        });

        PersonnellePageActivity.this.loadFriendsPreview();
    }

    /**
     * Affiche la boîte de dialogue de création de publication pour le profil personnel.
     */
    private void showCreatePostDialog(Uri initialImageUri) {
        pendingSelectedImageUri = initialImageUri;
        User user = userRepository.getUserById(currentUserId);

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_create_post, null);
        ImageView imgCreatePostAvatar = dialogView.findViewById(R.id.imgCreatePostAvatar);
        TextView tvCreatePostAuthorName = dialogView.findViewById(R.id.tvCreatePostAuthorName);
        EditText etCreatePostContent = dialogView.findViewById(R.id.etCreatePostContent);

        imgCreatePostPreviewDialog = dialogView.findViewById(R.id.imgCreatePostPreview);
        framePostImagePreviewDialog = dialogView.findViewById(R.id.framePostImagePreview);

        ImageButton ibCloseCreatePost = dialogView.findViewById(R.id.ibCloseCreatePost);
        ImageButton btnRemovePostImage = dialogView.findViewById(R.id.btnRemovePostImage);
        TextView btnAddImageToPost = dialogView.findViewById(R.id.btnAddImageToPost);
        TextView btnSubmitPost = dialogView.findViewById(R.id.btnSubmitPost);

        if (user != null) {
            ImageUtils.loadProfileImage(this, user.getProfileImage(), imgCreatePostAvatar);
            tvCreatePostAuthorName.setText(user.getName());
        } else {
            tvCreatePostAuthorName.setText(sessionManager.getName());
        }

        if (pendingSelectedImageUri != null) {
            imgCreatePostPreviewDialog.setImageURI(pendingSelectedImageUri);
            framePostImagePreviewDialog.setVisibility(View.VISIBLE);
        } else {
            framePostImagePreviewDialog.setVisibility(View.GONE);
        }

        btnAddImageToPost.setOnClickListener(v -> launchPostImageCropper());

        btnRemovePostImage.setOnClickListener(v -> {
            pendingSelectedImageUri = null;
            framePostImagePreviewDialog.setVisibility(View.GONE);
        });

        activeCreatePostDialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        ibCloseCreatePost.setOnClickListener(v -> {
            DialogUtils.safeDismiss(activeCreatePostDialog);
            activeCreatePostDialog = null;
        });

        btnSubmitPost.setOnClickListener(v -> {
            String content = etCreatePostContent.getText().toString().trim();
            if (content.isEmpty() && pendingSelectedImageUri == null) {
                Toasty.warning(this, getString(R.string.profile_enter_text_or_image), Toasty.LENGTH_SHORT).show();
                return;
            }

            etCreatePostContent.setFocusable(false);
            etCreatePostContent.setFocusableInTouchMode(false);
            btnSubmitPost.setEnabled(false);

            String savedImagePath = null;
            if (pendingSelectedImageUri != null) {
                String base64 = ImageUtils.uriToBase64(this, pendingSelectedImageUri);
                if (base64 != null && !base64.trim().isEmpty()) {
                    savedImagePath = base64;
                } else {
                    savedImagePath = ImageUtils.saveImageToInternalStorage(this, pendingSelectedImageUri);
                }
            }

            boolean success = postRepository.createPost(currentUserId, content, savedImagePath);
            if (success) {
                Toasty.success(this, getString(R.string.toast_post_added), Toasty.LENGTH_SHORT).show();
                DialogUtils.safeDismiss(activeCreatePostDialog);
                activeCreatePostDialog = null;
                pendingSelectedImageUri = null;
                loadUserDataAndPosts();
            } else {
                etCreatePostContent.setFocusable(true);
                etCreatePostContent.setFocusableInTouchMode(true);
                btnSubmitPost.setEnabled(true);
                Toasty.error(this, getString(R.string.profile_post_add_error), Toasty.LENGTH_SHORT).show();
            }
        });

        activeCreatePostDialog.show();
    }

    /**
     * Affiche la galerie complète des photos publiées par l'utilisateur.
     */
    private void showUserPhotosDialog() {
        User user = userRepository.getUserById(currentUserId);
        List<UserPhotosAdapter.PhotoItem> photoItems = new ArrayList<>();

        if (user != null) {
            if (user.getProfileImage() != null && !user.getProfileImage().trim().isEmpty()) {
                photoItems.add(new UserPhotosAdapter.PhotoItem(user.getProfileImage(), getString(R.string.photo_type_profile)));
            }
            if (user.getCoverImage() != null && !user.getCoverImage().trim().isEmpty()) {
                photoItems.add(new UserPhotosAdapter.PhotoItem(user.getCoverImage(), getString(R.string.photo_type_cover)));
            }
        }

        for (Post post : personalPostsList) {
            if (post.getImagePath() != null && !post.getImagePath().trim().isEmpty()) {
                photoItems.add(new UserPhotosAdapter.PhotoItem(post.getImagePath(), getString(R.string.profile_post_photo_format, post.getCreatedAt())));
            }
        }

        if (photoItems.isEmpty()) {
            Toasty.info(this, getString(R.string.profile_no_photos), Toasty.LENGTH_SHORT).show();
            return;
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_user_photos, null);
        RecyclerView rvUserPhotos = dialogView.findViewById(R.id.rvUserPhotos);
        ImageButton ibCloseUserPhotos = dialogView.findViewById(R.id.ibCloseUserPhotos);

        rvUserPhotos.setLayoutManager(new GridLayoutManager(this, 3));
        UserPhotosAdapter adapter = new UserPhotosAdapter(photoItems, item -> showImagePreviewDialog(item.getImagePath()));
        rvUserPhotos.setAdapter(adapter);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        ibCloseUserPhotos.setOnClickListener(v -> DialogUtils.safeDismiss(dialog));
        dialog.show();
    }

    /**
     * Affiche les options pour modifier ou voir la photo de profil (avatar).
     */
    private void showProfilePhotoOptions() {
        User user = userRepository.getUserById(currentUserId);
        String[] options = {getString(R.string.profile_view_avatar), getString(R.string.profile_change_avatar)};
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.photo_type_profile))
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (user != null && user.getProfileImage() != null && !user.getProfileImage().trim().isEmpty()) {
                            showImagePreviewDialog(user.getProfileImage());
                        } else {
                            Toasty.info(this, getString(R.string.profile_no_avatar_defined), Toasty.LENGTH_SHORT).show();
                        }
                    } else if (which == 1) {
                        launchProfileImageCropper();
                    }
                })
                .show();
    }

    /**
     * Affiche les options pour modifier ou voir la photo de couverture.
     */
    private void showCoverPhotoOptions() {
        User user = userRepository.getUserById(currentUserId);
        String[] options = {getString(R.string.profile_view_cover), getString(R.string.profile_change_cover)};
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.photo_type_cover))
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (user != null && user.getCoverImage() != null && !user.getCoverImage().trim().isEmpty()) {
                            showImagePreviewDialog(user.getCoverImage());
                        } else {
                            Toasty.info(this, getString(R.string.profile_no_cover_defined), Toasty.LENGTH_SHORT).show();
                        }
                    } else if (which == 1) {
                        launchCoverImageCropper();
                    }
                })
                .show();
    }

    private void showImagePreviewDialog(String imagePath) {
        if (imagePath == null || imagePath.trim().isEmpty()) {
            Toasty.warning(this, getString(R.string.profile_no_photo_available), Toasty.LENGTH_SHORT).show();
            return;
        }
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_image_preview, null);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);
        ImageButton ibDownload = dialogView.findViewById(R.id.ibDownloadPreview);
        ImageButton ibShare = dialogView.findViewById(R.id.ibSharePreview);

        if (ibClose != null) ibClose.bringToFront();
        if (ibShare != null) {
            ibShare.bringToFront();
            ibShare.setOnClickListener(v -> {
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, getString(R.string.profile_photo_share_subject));
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
            });
        }
        if (ibDownload != null) ibDownload.bringToFront();

        ImageUtils.loadFullImage(this, imagePath, imgEnlarged);
        if (imgEnlarged != null) {
            ImageUtils.enablePinchToZoom(imgEnlarged);
            imgEnlarged.setOnLongClickListener(v -> {
                showImageOptionsDialog(imagePath, () -> {
                    Toasty.success(this, getString(R.string.profile_photo_deleted), Toast.LENGTH_SHORT).show();
                    DialogUtils.safeDismiss(activeImageDialog);
                    loadUserDataAndPosts();
                });
                return true;
            });
        }

        ibDownload.setOnClickListener(v -> ImageUtils.downloadImageToGallery(this, imagePath));

        activeImageDialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(activeImageDialog));
        activeImageDialog.show();
    }

    private void showImageOptionsDialog(String imagePath, Runnable onDelete) {
        CharSequence[] options = onDelete != null ?
                new CharSequence[]{"Définir comme photo de profil", "Publier en story", "Supprimer"} :
                new CharSequence[]{"Définir comme photo de profil", "Publier en story"};

        new AlertDialog.Builder(this)
                .setTitle("Options de la photo")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            userRepository.updateUserProfileImage(currentUserId, imagePath);
                            sessionManager.setProfileImage(imagePath);
                            Toasty.success(this, "Photo de profil mise à jour avec succès !", Toast.LENGTH_SHORT).show();
                        }
                    } else if (which == 1) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            StoryRepository storyRepo = new StoryRepository(this);
                            boolean success = storyRepo.createStory(currentUserId, imagePath, "");
                            if (success) {
                                Toasty.success(this, "Photo publiée en story avec succès !", Toast.LENGTH_SHORT).show();
                            } else {
                                Toasty.error(this, "Erreur lors de la publication en story", Toast.LENGTH_SHORT).show();
                            }
                        }
                    } else if (which == 2 && onDelete != null) {
                        new AlertDialog.Builder(this)
                                .setTitle(getString(R.string.profile_delete_photo_title))
                                .setMessage(getString(R.string.profile_delete_photo_msg))
                                .setPositiveButton(R.string.delete, (d, w) -> {
                                    onDelete.run();
                                })
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                    }
                })
                .show();
    }

    private void showImagePreviewDialog(Post post) {
        if (post == null) return;
        java.util.List<String> imageList = post.getImageList();
        if (imageList.isEmpty() && post.getImagePath() != null && !post.getImagePath().trim().isEmpty() && !post.getImagePath().equalsIgnoreCase("null")) {
            imageList.add(post.getImagePath().trim());
        }
        if (imageList.isEmpty()) return;

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_image_preview, null);
        androidx.viewpager2.widget.ViewPager2 viewPagerPreview = dialogView.findViewById(R.id.viewPagerPreview);
        ImageView imgEnlarged = dialogView.findViewById(R.id.imgEnlarged);
        TextView tvPageIndicator = dialogView.findViewById(R.id.tvPageIndicator);
        ImageButton ibClose = dialogView.findViewById(R.id.ibClosePreview);
        ImageButton ibDownload = dialogView.findViewById(R.id.ibDownloadPreview);
        ImageButton ibShare = dialogView.findViewById(R.id.ibSharePreview);

        if (ibClose != null) ibClose.bringToFront();
        if (ibShare != null) {
            ibShare.bringToFront();
            ibShare.setOnClickListener(v -> {
                int currentItem = viewPagerPreview != null ? viewPagerPreview.getCurrentItem() : 0;
                postRepository.recordPostShare(post.getId(), currentUserId);
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_TEXT, getString(R.string.share_post_text_format, post.getAuthorName(), post.getContent() != null ? post.getContent() : ""));
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
            });
        }
        if (ibDownload != null) ibDownload.bringToFront();

        if (ibDownload != null) {
            ibDownload.bringToFront();
            ibDownload.setOnClickListener(v -> {
                if (imageList.size() > 1 && viewPagerPreview != null) {
                    int currentItem = viewPagerPreview.getCurrentItem();
                    if (currentItem < imageList.size()) {
                        ImageUtils.downloadImageToGallery(this, imageList.get(currentItem));
                    }
                } else if (!imageList.isEmpty()) {
                    ImageUtils.downloadImageToGallery(this, imageList.get(0));
                }
            });
        }

        if (imageList.size() > 1) {
            if (viewPagerPreview != null) viewPagerPreview.setVisibility(View.VISIBLE);
            if (imgEnlarged != null) imgEnlarged.setVisibility(View.GONE);

            td.teladoum.baobab.adapters.ImagePreviewPagerAdapter adapter = new td.teladoum.baobab.adapters.ImagePreviewPagerAdapter(this, imageList);
            adapter.setOnItemLongClickListener(imagePath -> {
                if (post != null && post.getUserId() == currentUserId) {
                    showAuthorPostImageOptionsDialog(imagePath, post);
                    return true;
                }
                return false;
            });
            if (viewPagerPreview != null) {
                viewPagerPreview.setAdapter(adapter);
            }
            if (tvPageIndicator != null) {
                tvPageIndicator.setVisibility(View.VISIBLE);
                tvPageIndicator.setText("1 / " + imageList.size());
                if (viewPagerPreview != null) {
                    viewPagerPreview.registerOnPageChangeCallback(new androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
                        @Override
                        public void onPageSelected(int position) {
                            super.onPageSelected(position);
                            tvPageIndicator.setText((position + 1) + " / " + imageList.size());
                        }
                    });
                }
            }
        } else {
            if (viewPagerPreview != null) viewPagerPreview.setVisibility(View.GONE);
            if (tvPageIndicator != null) tvPageIndicator.setVisibility(View.GONE);
            if (imgEnlarged != null) {
                imgEnlarged.setVisibility(View.VISIBLE);
                if (!imageList.isEmpty()) {
                    ImageUtils.loadFullImage(this, imageList.get(0), imgEnlarged);
                }
                ImageUtils.enablePinchToZoom(imgEnlarged);
                imgEnlarged.setOnLongClickListener(v -> {
                    if (post != null && post.getUserId() == currentUserId) {
                        showAuthorPostImageOptionsDialog(imageList.isEmpty() ? null : imageList.get(0), post);
                        return true;
                    }
                    return false;
                });
            }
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
                boolean nowLiked = postRepository.toggleLikePost(post.getId(), currentUserId);
                btnLikePreview.setText(nowLiked ? getString(R.string.btn_liked) : getString(R.string.btn_like_action));
                Toasty.success(this, getString(R.string.toast_reaction_updated), Toast.LENGTH_SHORT).show();

                if (tvPreviewStats != null) {
                    int newLikesCount = td.teladoum.baobab.repositories.PostRepository.getLikesCountForPost(post.getId());
                    String stats = "👍 " + newLikesCount + "    💬 " + post.getCommentsCount() + "    ↪️ " + post.getSharesCount();
                    tvPreviewStats.setText(stats);
                }

                if (tvPreviewReaction != null) {
                    if (nowLiked) {
                        tvPreviewReaction.setVisibility(View.VISIBLE);
                        tvPreviewReaction.setText("👍");
                        tvPreviewReaction.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(this, R.color.text_color_bleu)));
                    } else {
                        tvPreviewReaction.setVisibility(View.GONE);
                    }
                }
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

        if (btnCommentPreview != null) {
            btnCommentPreview.setText(getString(R.string.btn_comment_count, post.getCommentsCount()));
            btnCommentPreview.setOnClickListener(v -> {
                DialogUtils.safeDismiss(activeImageDialog);
                Intent intent = new Intent(this, CommenterActivity.class);
                intent.putExtra("post_id", post.getId());
                startActivity(intent);
            });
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

        activeImageDialog = new AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create();

        if (ibClose != null) {
            ibClose.bringToFront();
            ibClose.setOnClickListener(v -> DialogUtils.safeDismiss(activeImageDialog));
        }
        activeImageDialog.setOnDismissListener(d -> {
            activeImageDialog = null;
            loadUserDataAndPosts();
        });
        activeImageDialog.show();
    }

    private void showAuthorPostImageOptionsDialog(String imagePath, Post post) {
        if (post == null || post.getUserId() != currentUserId) return;

        CharSequence[] options = new CharSequence[]{
                "Définir comme photo de profil",
                "Publier en story",
                "Supprimer"
        };

        new AlertDialog.Builder(this)
                .setTitle("Options de la photo")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            userRepository.updateUserProfileImage(currentUserId, imagePath);
                            sessionManager.setProfileImage(imagePath);
                            Toasty.success(this, "Photo de profil mise à jour avec succès !", Toast.LENGTH_SHORT).show();
                        }
                    } else if (which == 1) {
                        if (imagePath != null && !imagePath.trim().isEmpty()) {
                            StoryRepository storyRepo = new StoryRepository(this);
                            boolean success = storyRepo.createStory(currentUserId, imagePath, "");
                            if (success) {
                                Toasty.success(this, "Photo publiée en story avec succès !", Toast.LENGTH_SHORT).show();
                            } else {
                                Toasty.error(this, "Erreur lors de la publication en story", Toast.LENGTH_SHORT).show();
                            }
                        }
                    } else if (which == 2) {
                        new AlertDialog.Builder(this)
                                .setTitle(getString(R.string.dialog_title_delete_photo))
                                .setMessage(getString(R.string.dialog_msg_delete_photo))
                                .setPositiveButton("Supprimer", (d, w) -> {
                                    postRepository.deletePost(post.getId(), currentUserId);
                                    Toasty.success(this, "Publication supprimée", Toast.LENGTH_SHORT).show();
                                    DialogUtils.safeDismiss(activeImageDialog);
                                    loadUserDataAndPosts();
                                })
                                .setNegativeButton("Annuler", null)
                                .show();
                    }
                })
                .show();
    }

    /**
     * Affiche la boîte de dialogue pour modifier une publication personnelle existante.
     */
    private void showEditPostDialog(Post post) {
        if (post == null) return;
        final EditText etEditContent = new EditText(this);
        etEditContent.setText(post.getContent());
        etEditContent.setPadding(32, 32, 32, 32);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.institution_edit_publication_title))
                .setView(etEditContent)
                .setPositiveButton(R.string.btn_save, (dialog, which) -> {
                    String newText = etEditContent.getText().toString().trim();
                    etEditContent.setFocusable(false);
                    etEditContent.setFocusableInTouchMode(false);
                    boolean updated = postRepository.updatePost(post.getId(), currentUserId, newText, post.getImagePath());
                    if (updated) {
                        Toasty.success(this, getString(R.string.profile_post_updated_success), Toast.LENGTH_SHORT).show();
                        loadUserDataAndPosts();
                    } else {
                        etEditContent.setFocusable(true);
                        etEditContent.setFocusableInTouchMode(true);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Affiche la confirmation pour supprimer une publication personnelle.
     */
    private void showDeletePostDialog(Post post) {
        if (post == null) return;
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_title_delete_publication))
                .setMessage(getString(R.string.dialog_msg_delete_publication))
                .setPositiveButton("Supprimer", (dialog, which) -> {
                    boolean deleted = postRepository.deletePost(post.getId(), currentUserId);
                    if (deleted) {
                        Toasty.success(this, "Publication supprimée", Toasty.LENGTH_SHORT).show();
                        loadUserDataAndPosts();
                    } else {
                        Toasty.error(this, "Erreur lors de la suppression", Toasty.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void showDashboardDialog() {
        int postsCount = personalPostsList.size();
        int friendsCount = friendRepository.getFriendsList(currentUserId, null).size();
        int blockedCount = userRepository.getBlockedCount(currentUserId);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.personal_dashboard_title))
                .setMessage(getString(R.string.personal_dashboard_summary) +
                        "• Publications : " + postsCount + "\n" +
                        "• Ami(e)s : " + friendsCount + "\n" +
                        "• Comptes bloqué(e)s : " + blockedCount + "\n\n" +
                        "Votre page personnelle résume l'ensemble de vos publications et de vos interactions.")
                .setPositiveButton("Fermer", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUserDataAndPosts();
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * Charge l'aperçu de la liste des amis pour l'affichage sur la page personnelle.
     */
    private void loadFriendsPreview() {
        LinearLayout listAmisContainer = findViewById(R.id.list_d_amis_frequent);
        TextView tvSeeAllFriends = findViewById(R.id.tvSeeAllFriends);
        
        User user = userRepository.getUserById(currentUserId);
        boolean isPrivate = user != null && user.isPrivateProfile();

        if (tvSeeAllFriends != null) {
            tvSeeAllFriends.setOnClickListener(v -> {
                if (isPrivate) {
                    Toasty.info(this, getString(R.string.profile_friends_hidden_private), Toast.LENGTH_SHORT).show();
                    return;
                }
                startActivity(new Intent(PersonnellePageActivity.this, AmiActivity.class));
            });
        }

        if (listAmisContainer != null) {
            listAmisContainer.removeAllViews();
            if (isPrivate) {
                listAmisContainer.setAlpha(0.5f);
                listAmisContainer.setClickable(false);
                listAmisContainer.setEnabled(false);
                TextView tvPrivateNotice = new TextView(this);
                tvPrivateNotice.setText(R.string.private_friends_notice);
                tvPrivateNotice.setPadding(12, 12, 12, 12);
                listAmisContainer.addView(tvPrivateNotice);
                return;
            }

            listAmisContainer.setAlpha(1.0f);
            listAmisContainer.setClickable(true);
            listAmisContainer.setEnabled(true);

            List<User> friends = friendRepository.getFriendsList(currentUserId, null);
            if (friends != null && !friends.isEmpty()) {
                int count = Math.min(friends.size(), 6);
                for (int i = 0; i < count; i++) {
                    User friend = friends.get(i);
                    LinearLayout itemLayout = new LinearLayout(this);
                    itemLayout.setOrientation(LinearLayout.VERTICAL);
                    itemLayout.setGravity(android.view.Gravity.CENTER);
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
                    params.setMargins(4, 0, 4, 0);
                    itemLayout.setLayoutParams(params);

                    ImageView imgAvatar = new ImageView(this);
                    imgAvatar.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(70), dpToPx(70)));
                    imgAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    ImageUtils.loadProfileImage(this, friend.getProfileImage(), imgAvatar);

                    TextView tvName = new TextView(this);
                    tvName.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                    tvName.setGravity(android.view.Gravity.CENTER);
                    tvName.setTextSize(12);
                    tvName.setMaxLines(2);
                    tvName.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    tvName.setTextColor(getResources().getColor(R.color.chat_quote_text_dark));
                    tvName.setText(friend.getName() != null ? friend.getName() : getString(R.string.friend_default_name));

                    itemLayout.addView(imgAvatar);
                    itemLayout.addView(tvName);

                    itemLayout.setOnClickListener(v -> {
                        Intent intent = new Intent(PersonnellePageActivity.this, UserPageActivity.class);
                        intent.putExtra("user_id", friend.getId());
                        intent.putExtra("user_name", friend.getName());
                        intent.putExtra("user_profile_image", friend.getProfileImage());
                        startActivity(intent);
                    });

                    listAmisContainer.addView(itemLayout);
                }
            } else {
                TextView tvNoFriends = new TextView(this);
                tvNoFriends.setText(R.string.no_friends_moment);
                tvNoFriends.setPadding(12, 12, 12, 12);
                listAmisContainer.addView(tvNoFriends);
            }
        }
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
