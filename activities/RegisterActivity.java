package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.facebook.AccessToken;
import com.facebook.CallbackManager;
import com.facebook.FacebookCallback;
import com.facebook.FacebookException;
import com.facebook.GraphRequest;
import com.facebook.login.LoginResult;
import com.facebook.login.widget.LoginButton;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FacebookAuthProvider;
import com.google.firebase.auth.FirebaseAuth;

import org.json.JSONObject;

import java.util.Arrays;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.firebase.FirebaseHelper;
import td.teladoum.baobab.models.User;
import td.teladoum.baobab.repositories.NotificationRepository;
import td.teladoum.baobab.repositories.UserRepository;
import td.teladoum.baobab.utils.PasswordUtils;
import td.teladoum.baobab.utils.SessionManager;

/**
 * Activité d'inscription (Register).
 * Valide le format de l'adresse email, vérifie la confirmation du mot de passe
 * et enregistre le nouveau compte dans la base de données.
 */
public class RegisterActivity extends AppCompatActivity {

    private EditText etRegisterEmail;
    private EditText etPassword;
    private EditText etConfirmPassword;
    private CheckBox cbShowPassword;
    private Button btnRegister;
    private Button btnGoogleLogin;
    private LoginButton btnFacebookLogin;
    private CallbackManager callbackManager;
    private GoogleSignInClient googleSignInClient;
    private SessionManager sessionManager;
    private TextView tvLogin;
    private ProgressBar progressBar;
    private android.widget.LinearLayout phoneLayout;
    private Button btnSelectCountry;
    private td.teladoum.baobab.helpers.CountryPhoneHelper.Country selectedCountry = new td.teladoum.baobab.helpers.CountryPhoneHelper.Country("Tchad", "+235", 8);

    private final ActivityResultLauncher<Intent> googleSignInLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            Task<GoogleSignInAccount> task =
                                    GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                            handleGoogleSignInResult(task);
                        }
                    }
            );

    private td.teladoum.baobab.viewmodels.RegisterViewModel registerViewModel;
    private UserRepository userRepository;

    /**
     * Point d'entrée de l'activité d'inscription : initialisation des vues,
     * configuration de l'authentification Google/Facebook et des conditions d'utilisation.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // true = icônes sombres (pour fond clair), false = icônes blanches (pour fond sombre)
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        etRegisterEmail = findViewById(R.id.etRegisterEmail);
        if (etRegisterEmail != null) {
            etRegisterEmail.setHint(getString(R.string.hint_email_or_phone));
        }
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        cbShowPassword = findViewById(R.id.cbShowPasswordRegister);
        btnRegister = findViewById(R.id.btnRegister);
        btnGoogleLogin = findViewById(R.id.btnGoogleLogin);
        btnFacebookLogin = findViewById(R.id.btnFacebookLogin);
        tvLogin = findViewById(R.id.tvLogin);
        progressBar = findViewById(R.id.progressBar);
        phoneLayout = findViewById(R.id.phone_layout);
        sessionManager = new SessionManager(this);
        setupGoogleSignIn();
        btnSelectCountry = findViewById(R.id.btnSelectCountry);
        if (btnSelectCountry != null) {
            btnSelectCountry.setOnClickListener(v -> {
                td.teladoum.baobab.helpers.CountryPhoneHelper.showCountrySelectorDialog(this, country -> {
                    selectedCountry = country;
                    btnSelectCountry.setText(country.name + " (" + country.code + ")");
                    if (etRegisterEmail != null) {
                        etRegisterEmail.setText(country.code);
                        etRegisterEmail.setSelection(etRegisterEmail.getText().length());
                    }
                });
            });
        }

        etRegisterEmail.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String input = s.toString().trim();
                if (input.startsWith("00")) {
                    String corrected = "+" + input.substring(2);
                    etRegisterEmail.setText(corrected);
                    etRegisterEmail.setSelection(corrected.length());
                    return;
                }

                boolean isPhone = !input.isEmpty() && !UserRepository.isEmailInput(input) && input.matches("^[0-9+]+$");
                if (isPhone) {
                    if (phoneLayout != null) phoneLayout.setVisibility(View.VISIBLE);

                    if (!input.startsWith("+") && input.matches("^(235|237|225|33|221|223|226|227|242|243|32|1)[0-9].*")) {
                        String corrected = "+" + input;
                        etRegisterEmail.setText(corrected);
                        etRegisterEmail.setSelection(corrected.length());
                        return;
                    }

                    td.teladoum.baobab.helpers.CountryPhoneHelper.Country detected = td.teladoum.baobab.helpers.CountryPhoneHelper.detectCountryFromInput(input);
                    if (detected != null) {
                        selectedCountry = detected;
                        if (btnSelectCountry != null) {
                            btnSelectCountry.setText(detected.name + " (" + detected.code + ")");
                        }
                    }
                } else {
                    if (phoneLayout != null) phoneLayout.setVisibility(View.GONE);
                }
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });

        setupFacebookLogin();

        registerViewModel = new androidx.lifecycle.ViewModelProvider(this).get(td.teladoum.baobab.viewmodels.RegisterViewModel.class);
        registerViewModel.getIsLoadingLiveData().observe(this, isLoading -> {
            if (progressBar != null) progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            if (btnRegister != null) btnRegister.setEnabled(!isLoading);
        });
        registerViewModel.getErrorMessageLiveData().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                Toasty.error(this, msg, Toasty.LENGTH_SHORT).show();
            }
        });

        userRepository = new UserRepository(this);

        cbShowPassword.setOnCheckedChangeListener((buttonView, isChecked) -> {
            int inputType = isChecked
                    ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                    : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

            etPassword.setInputType(inputType);
            etConfirmPassword.setInputType(inputType);

            etPassword.setSelection(etPassword.getText().length());
            etConfirmPassword.setSelection(etConfirmPassword.getText().length());
        });

        btnRegister.setOnClickListener(v -> registerUser());

        TextView tvPrivacyPolicyRegister = findViewById(R.id.tvPrivacyPolicyRegister);
        if (tvPrivacyPolicyRegister != null) {
            tvPrivacyPolicyRegister.setOnClickListener(v -> showPrivacyPolicyDialog(this));
        }

        if (tvLogin != null) {
            tvLogin.setOnClickListener(v -> {
                startActivity(new Intent(RegisterActivity.this, LoginActivity.class));
                finish();
            });
        }
    }

    /**
     * Affiche la boîte de dialogue contenant la politique de confidentialité de l'application.
     */
    public static void showPrivacyPolicyDialog(android.content.Context context) {
        if (context == null) return;
        String privacyText = context.getString(R.string.privacy_policy_content);

        new androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.privacy_policy_title))
                .setMessage(privacyText)
                .setPositiveButton(context.getString(R.string.btn_i_understand), null)
                .show();
    }

    /**
     * Valide les champs de saisie (e-mail, mot de passe) et initie le processus d'inscription.
     */
    private void registerUser() {
        String identifier = etRegisterEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();

        if (identifier.isEmpty()) {
            etRegisterEmail.setError(getString(R.string.hint_email_or_phone));
            etRegisterEmail.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError(getString(R.string.error_password_required));
            etPassword.requestFocus();
            return;
        }

        if (password.length() < 6) {
            etPassword.setError(getString(R.string.toast_password_too_short));
            etPassword.requestFocus();
            return;
        }

        if (!password.equals(confirmPassword)) {
            etConfirmPassword.setError(getString(R.string.error_passwords_dont_match));
            etConfirmPassword.requestFocus();
            return;
        }

        if (userRepository.identifierExists(identifier)) {
            etRegisterEmail.setError(getString(R.string.error_email_exists));
            etRegisterEmail.requestFocus();
            return;
        }

        boolean isPhone = !UserRepository.isEmailInput(identifier);

        if (isPhone) {
            td.teladoum.baobab.helpers.CountryPhoneHelper.Country countryToUse = selectedCountry != null ? selectedCountry : td.teladoum.baobab.helpers.CountryPhoneHelper.detectCountryFromInput(identifier);
            if (countryToUse != null) {
                validateAndProceedPhone(identifier, password, countryToUse);
            } else {
                td.teladoum.baobab.helpers.CountryPhoneHelper.showCountrySelectorDialog(this, country -> {
                    selectedCountry = country;
                    if (btnSelectCountry != null) btnSelectCountry.setText(country.name + " (" + country.code + ")");
                    validateAndProceedPhone(identifier, password, country);
                });
            }
        } else {
            if (userRepository.identifierExists(identifier)) {
                etRegisterEmail.setError(getString(R.string.error_email_exists));
                etRegisterEmail.requestFocus();
                return;
            }
            proceedRegistration(identifier, password, null);
        }
    }

    /**
     * Valide le numéro de téléphone saisi selon l'indicatif du pays sélectionné.
     */
    private void validateAndProceedPhone(String identifier, String password, td.teladoum.baobab.helpers.CountryPhoneHelper.Country country) {
        String cleanLocal = identifier.replaceAll("[^0-9]", "");
        if (cleanLocal.startsWith(country.code.replace("+", ""))) {
            cleanLocal = cleanLocal.substring(country.code.replace("+", "").length());
        }
        if (!td.teladoum.baobab.helpers.CountryPhoneHelper.validateLocalNumber(cleanLocal, country.localDigits)) {
            Toasty.error(this, getString(R.string.error_phone_local_digits, country.name, country.code, country.localDigits), Toast.LENGTH_LONG).show();
            return;
        }
        String fullPhone = country.code + cleanLocal;
        String registerEmail = "phone_" + fullPhone.replaceAll("[^0-9]", "") + "@baobabtd.app";

        if (userRepository.identifierExists(registerEmail)) {
            etRegisterEmail.setError(getString(R.string.error_email_exists));
            etRegisterEmail.requestFocus();
            return;
        }

        LoginActivity.showPhoneVerificationDialog(this, fullPhone, () -> proceedRegistration(registerEmail, password, fullPhone));
    }

    /**
     * Crée le compte utilisateur dans Firebase Auth et enregistre les données dans la base locale.
     */
    private void proceedRegistration(String email, String password, String phone) {
        setFieldsInteractable(false);
        setAuxiliaryViewsVisibility(View.GONE);
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        btnRegister.setEnabled(false);

        String hashedPassword = PasswordUtils.hashPassword(password);

        // Enregistrement cloud dans Firebase Auth avec vérification
        try {
            FirebaseHelper.getInstance().registerUser(email, password, task -> {
                if (task.isSuccessful() || (task.getException() != null && task.getException().getMessage() != null && task.getException().getMessage().contains("already in use"))) {
                    com.google.firebase.auth.FirebaseUser fbUser = FirebaseHelper.getInstance().getAuth().getCurrentUser();
                    if (fbUser != null && !fbUser.isEmailVerified() && phone == null) {
                        try {
                            fbUser.sendEmailVerification();
                        } catch (Exception ignored) {}
                        Toasty.info(RegisterActivity.this, getString(R.string.toast_email_verification_sent), Toast.LENGTH_LONG).show();
                    }
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    Intent intent = new Intent(RegisterActivity.this, CreateProfileActivity.class);
                    intent.putExtra("email", email);
                    intent.putExtra("password", hashedPassword);
                    if (phone != null) intent.putExtra("phone", phone);
                    startActivity(intent);
                    finish();
                } else {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    btnRegister.setEnabled(true);
                    setFieldsInteractable(true);
                    setAuxiliaryViewsVisibility(View.VISIBLE);
                    String errorMsg = task.getException() != null ? task.getException().getMessage() : getString(R.string.error_cloud_registration);
                    Toasty.error(RegisterActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                }
            });
        } catch (Exception e) {
            android.util.Log.e("RegisterActivity", "Exception during registration: " + e.getMessage(), e);
            if (progressBar != null) progressBar.setVisibility(View.GONE);
            btnRegister.setEnabled(true);
            setFieldsInteractable(true);
            setAuxiliaryViewsVisibility(View.VISIBLE);
            Toasty.error(RegisterActivity.this, "Erreur réseau / SSL : " + (e.getMessage() != null ? e.getMessage() : "Connexion impossible"), Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Active ou désactive l'interactivité des champs du formulaire d'inscription.
     */
    private void setFieldsInteractable(boolean interactable) {
        if (etRegisterEmail != null) {
            etRegisterEmail.setFocusable(interactable);
            etRegisterEmail.setFocusableInTouchMode(interactable);
            etRegisterEmail.setClickable(interactable);
        }
        if (etPassword != null) {
            etPassword.setFocusable(interactable);
            etPassword.setFocusableInTouchMode(interactable);
            etPassword.setClickable(interactable);
        }
        if (etConfirmPassword != null) {
            etConfirmPassword.setFocusable(interactable);
            etConfirmPassword.setFocusableInTouchMode(interactable);
            etConfirmPassword.setClickable(interactable);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (callbackManager != null) {
            callbackManager.onActivityResult(requestCode, resultCode, data);
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    /**
     * Configure le SDK de connexion Facebook pour l'inscription sociale.
     */
    private void setupFacebookLogin() {
        try {
            if (btnFacebookLogin != null) {
                btnFacebookLogin.setVisibility(View.VISIBLE);
            }
            callbackManager = CallbackManager.Factory.create();
            if (btnFacebookLogin == null) return;
            btnFacebookLogin.setPermissions(Arrays.asList("email", "public_profile"));

            btnFacebookLogin.registerCallback(callbackManager, new FacebookCallback<LoginResult>() {
                @Override
                public void onSuccess(LoginResult loginResult) {
                    handleFacebookAccessToken(loginResult.getAccessToken());
                }

                @Override
                public void onCancel() {
                    Toasty.warning(RegisterActivity.this, getString(R.string.toast_fb_login_cancelled), Toasty.LENGTH_SHORT).show();
                }

                @Override
                public void onError(FacebookException error) {
                    Toasty.error(RegisterActivity.this, getString(R.string.toast_fb_error) + error.getMessage(), Toasty.LENGTH_SHORT).show();
                }
            });
        } catch (Exception e) {
            android.util.Log.e("RegisterActivity", "Facebook SDK setup error: " + e.getMessage());
        }
    }

    /**
     * Traite le jeton d'accès Facebook pour authentifier et inscrire l'utilisateur.
     */
    private void handleFacebookAccessToken(AccessToken token) {
        AuthCredential credential = FacebookAuthProvider.getCredential(token.getToken());
        FirebaseAuth.getInstance().signInWithCredential(credential)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        GraphRequest request = GraphRequest.newMeRequest(
                                token,
                                (object, response) -> {
                                    try {
                                        String email = null;
                                        String name = getString(R.string.default_facebook_user);
                                        String photoUrl = null;

                                        if (object != null) {
                                            if (object.has("email")) {
                                                email = object.getString("email");
                                            }
                                            if (object.has("name")) {
                                                name = object.getString("name");
                                            }
                                            if (object.has("picture")) {
                                                JSONObject pictureData = object.getJSONObject("picture").optJSONObject("data");
                                                if (pictureData != null && pictureData.has("url")) {
                                                    photoUrl = pictureData.getString("url");
                                                }
                                            }
                                        }

                                        if (email == null || email.isEmpty()) {
                                            email = "fb_" + token.getUserId() + "@facebook.com";
                                        }

                                        onSocialLoginSuccess(email, name, photoUrl);

                                    } catch (Exception e) {
                                        Toasty.error(RegisterActivity.this, getString(R.string.toast_fb_profile_error), Toasty.LENGTH_SHORT).show();
                                    }
                                }
                        );

                        Bundle parameters = new Bundle();
                        parameters.putString("fields", "id,name,email,picture.type(large)");
                        request.setParameters(parameters);
                        request.executeAsync();
                    } else {
                        Toasty.error(RegisterActivity.this, getString(R.string.toast_fb_auth_error, (task.getException() != null ? task.getException().getMessage() : "")), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /**
     * Gère le succès de l'inscription via une authentification sociale.
     */
    private void onSocialLoginSuccess(String email, String name, String photoUrl) {
        User user = userRepository.findOrCreateSocialUser(email, name, photoUrl);
        if (user != null) {
            NotificationRepository notificationRepo = new NotificationRepository(this);
            notificationRepo.clearNotificationsForOtherUsers(user.getId());

            SessionManager sessionManager = new SessionManager(this);
            sessionManager.createSession(
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getProfileImage()
            );

            Toasty.success(this, getString(R.string.welcome_user, user.getName()), Toasty.LENGTH_SHORT).show();
            startActivity(new Intent(RegisterActivity.this, AcceuilActivity.class));
            finish();
        } else {
            Toasty.warning(this, getString(R.string.toast_social_login_error), Toasty.LENGTH_SHORT).show();
        }
    }

    /**
     * Configure les options et le client pour l'inscription avec Google Sign-In.
     */
    private void setupGoogleSignIn() {
        GoogleSignInOptions.Builder gsoBuilder = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestProfile();

        int webClientIdRes = getResources().getIdentifier("default_web_client_id", "string", getPackageName());
        if (webClientIdRes != 0) {
            gsoBuilder.requestIdToken(getString(webClientIdRes));
        }

        GoogleSignInOptions gso = gsoBuilder.build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        if (btnGoogleLogin != null) {
            btnGoogleLogin.setOnClickListener(v -> {
                if (googleSignInClient != null) {
                    googleSignInClient.signOut().addOnCompleteListener(task -> {
                        Intent signInIntent = googleSignInClient.getSignInIntent();
                        googleSignInLauncher.launch(signInIntent);
                    });
                }
            });
        }
    }

    /**
     * Traite le résultat de la tentative de connexion/inscription Google.
     */
    private void handleGoogleSignInResult(Task<GoogleSignInAccount> completedTask) {
        try {
            GoogleSignInAccount account = completedTask.getResult(ApiException.class);
            if (account != null) {
                String email = account.getEmail();
                String firstName = account.getGivenName();
                String lastName = account.getFamilyName();
                String displayName = account.getDisplayName();
                String photoUrl = account.getPhotoUrl() != null ? account.getPhotoUrl().toString() : null;

                if (email != null && !email.isEmpty()) {
                    onGoogleSignInSuccess(email, firstName, lastName, displayName, photoUrl);
                } else {
                    Toasty.warning(this, getString(R.string.toast_google_email_error), Toast.LENGTH_SHORT).show();
                }
            }
        } catch (ApiException e) {
            int statusCode = e.getStatusCode();
            if (statusCode == 12500 || statusCode == 10) {
                Toasty.error(this, getString(R.string.register_google_error_format, statusCode), Toast.LENGTH_LONG).show();
            } else if (statusCode == 12501) {
                Toasty.info(this, getString(R.string.register_google_cancelled), Toast.LENGTH_SHORT).show();
            } else {
                Toasty.error(this, getString(R.string.register_google_unavailable_format, statusCode), Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * Finalise l'inscription suite à un succès d'authentification Google.
     */
    private void onGoogleSignInSuccess(String email, String firstName, String lastName, String displayName, String photoUrl) {
        String name = displayName != null && !displayName.trim().isEmpty() ? displayName : ((firstName != null ? firstName : "") + " " + (lastName != null ? lastName : "")).trim();
        if (name.isEmpty()) name = "Utilisateur Google";

        User user = userRepository.findOrCreateSocialUser(email, name, photoUrl);
        boolean isProfileComplete = user != null &&
                ((user.getDob() != null && !user.getDob().trim().isEmpty()) ||
                        (user.getCountry() != null && !user.getCountry().trim().isEmpty()));

        if (user != null && isProfileComplete) {
            NotificationRepository notificationRepo = new NotificationRepository(this);
            notificationRepo.clearNotificationsForOtherUsers(user.getId());

            sessionManager.createSession(
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getProfileImage()
            );

            Toasty.success(this, "Bienvenue " + user.getName(), Toast.LENGTH_SHORT).show();
            startActivity(new Intent(RegisterActivity.this, AcceuilActivity.class));
            finish();
        } else {
            Intent intent = new Intent(RegisterActivity.this, CreateProfileActivity.class);
            intent.putExtra("email", email);
            intent.putExtra("first_name", firstName != null ? firstName : "");
            intent.putExtra("last_name", lastName != null ? lastName : (displayName != null ? displayName : ""));
            if (photoUrl != null) intent.putExtra("photo_url", photoUrl);
            startActivity(intent);
            finish();
        }
    }

    private void setAuxiliaryViewsVisibility(int visibility) {
        if (btnGoogleLogin != null) btnGoogleLogin.setVisibility(visibility);
        if (btnRegister != null) btnRegister.setVisibility(visibility);
        if (btnFacebookLogin != null) btnFacebookLogin.setVisibility(visibility);
        if (cbShowPassword != null) cbShowPassword.setVisibility(visibility);
        if (tvLogin != null) tvLogin.setVisibility(visibility);
        View tvPrivacyPolicyRegister = findViewById(R.id.tvPrivacyPolicyRegister);
        if (tvPrivacyPolicyRegister != null) tvPrivacyPolicyRegister.setVisibility(visibility);
        if (phoneLayout != null) phoneLayout.setVisibility(visibility);
    }
}

