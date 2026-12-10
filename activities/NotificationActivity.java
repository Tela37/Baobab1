package td.teladoum.baobab.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.util.ArrayList;
import java.util.List;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;
import td.teladoum.baobab.adapters.NotificationAdapter;
import td.teladoum.baobab.models.AppNotification;
import td.teladoum.baobab.repositories.NotificationRepository;
import td.teladoum.baobab.utils.SessionManager;

/**
 * 📚 [GUIDE PÉDAGOGIQUE - NotificationActivity]
 * Cette activité gère l'affichage et la gestion des notifications (likes, commentaires, demandes d'amis).
 * Elle intègre :
 * - Un RecyclerView pour afficher la liste avec le pattern MVVM (ViewModel).
 * - Un SwipeRefreshLayout pour actualiser les notifications en tirant vers le bas.
 * - La gestion des clics pour rediriger l'utilisateur vers la publication ou l'écran concerné.
 */
public class NotificationActivity extends AppCompatActivity {

    private RecyclerView rvNotifications;
    private View layoutEmptyNotifications;
    private SwipeRefreshLayout swipeRefreshNotifications;

    private td.teladoum.baobab.viewmodels.NotificationViewModel viewModel;
    private NotificationRepository notificationRepository;
    private SessionManager sessionManager;

    private NotificationAdapter adapter;
    private final List<AppNotification> notificationList = new ArrayList<>();

    /**
     * [CYCLE DE VIE - onCreate]
     * Initialise l'interface, configure le RecyclerView, observe le ViewModel pour les mises à jour en direct
     * et gère le rafraîchissement tactile (SwipeRefreshLayout).
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        Toolbar toolbar = findViewById(R.id.toolbarNotifications);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(getString(R.string.title_notifications));
        }

        sessionManager = new SessionManager(this);
        notificationRepository = new NotificationRepository(this);

        rvNotifications = findViewById(R.id.rvNotifications);
        layoutEmptyNotifications = findViewById(R.id.layoutEmptyNotifications);
        swipeRefreshNotifications = findViewById(R.id.swipeRefreshNotifications);

        rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        rvNotifications.setHasFixedSize(true);

        // Configuration de l'adaptateur et de la navigation au clic sur une notification
        adapter = new NotificationAdapter(this, notificationList, notification -> {
            notificationRepository.markAllAsRead(sessionManager.getUserId());
            String targetType = notification.getTargetType();
            String type = notification.getType();

            // Redirection intelligente selon le type de notification (Publication, Ami ou Accueil)
            if ("POST".equalsIgnoreCase(targetType) ||
                    "POST_LIKE".equals(type) ||
                    "POST_REACTION".equals(type) ||
                    "POST_COMMENT".equals(type) ||
                    "COMMENT_MENTION".equals(type)) {
                Intent intent = new Intent(NotificationActivity.this, CommenterActivity.class);
                intent.putExtra("post_id", notification.getTargetId());
                startActivity(intent);
            } else if ("USER".equalsIgnoreCase(targetType) || "FRIEND_REQUEST".equals(type) || "FRIEND_ACCEPT".equals(type)) {
                Intent intent = new Intent(NotificationActivity.this, AmiActivity.class);
                startActivity(intent);
            } else {
                Intent intent = new Intent(NotificationActivity.this, AcceuilActivity.class);
                startActivity(intent);
            }
        }, () -> {
            Toasty.info(this, getString(R.string.toast_loading_previous_notifications), Toasty.LENGTH_SHORT).show();
        });

        rvNotifications.setAdapter(adapter);

        // Observation du ViewModel (Reactive UI) pour rafraîchir la liste automatiquement
        viewModel = new androidx.lifecycle.ViewModelProvider(this).get(td.teladoum.baobab.viewmodels.NotificationViewModel.class);
        viewModel.getNotificationsLiveData().observe(this, newNotifications -> {
            notificationList.clear();
            if (newNotifications != null) {
                notificationList.addAll(newNotifications);
            }
            if (adapter != null) {
                adapter.updateData(notificationList);
            }
            boolean isEmpty = notificationList.isEmpty();
            if (layoutEmptyNotifications != null) {
                layoutEmptyNotifications.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            }
            if (rvNotifications != null) {
                rvNotifications.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            }
        });

        // Gestion du geste "Tirer pour rafraîchir" (Swipe to Refresh)
        if (swipeRefreshNotifications != null) {
            swipeRefreshNotifications.setOnRefreshListener(() -> {
                loadNotifications();
                swipeRefreshNotifications.setRefreshing(false);
            });
        }

        loadNotifications();
        td.teladoum.baobab.helpers.BottomNavigationHelper.setupBottomNavigation(this, td.teladoum.baobab.helpers.BottomNavigationHelper.TAB_NOTIFICATIONS);
    }

    /**
     * [CYCLE DE VIE - onResume]
     * Recharge les notifications dès que l'utilisateur revient sur l'écran.
     */
    @Override
    protected void onResume() {
        super.onResume();
        td.teladoum.baobab.helpers.BottomNavigationHelper.setupBottomNavigation(this, td.teladoum.baobab.helpers.BottomNavigationHelper.TAB_NOTIFICATIONS);
        loadNotifications();
    }

    /**
     * Charge les notifications depuis la base de données locale, puis synchronise avec le Cloud.
     */
    private void loadNotifications() {
        if (notificationRepository == null) return;

        List<AppNotification> newNotifications = notificationRepository.getNotificationsForUser(sessionManager.getUserId());
        notificationList.clear();
        notificationList.addAll(newNotifications);
        if (adapter != null) {
            adapter.updateData(notificationList);
        }

        boolean isEmpty = notificationList.isEmpty();
        if (layoutEmptyNotifications != null) {
            layoutEmptyNotifications.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        }
        if (rvNotifications != null) {
            rvNotifications.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        }

        notificationRepository.loadNotificationsFromCloud(sessionManager.getUserId(), () -> {
            List<AppNotification> cloudNotifications = notificationRepository.getNotificationsForUser(sessionManager.getUserId());
            notificationList.clear();
            notificationList.addAll(cloudNotifications);
            if (adapter != null) {
                adapter.updateData(notificationList);
            }

            boolean empty = notificationList.isEmpty();
            if (layoutEmptyNotifications != null) {
                layoutEmptyNotifications.setVisibility(empty ? View.VISIBLE : View.GONE);
            }
            if (rvNotifications != null) {
                rvNotifications.setVisibility(empty ? View.GONE : View.VISIBLE);
            }
        });
    }

    /**
     * [MENU D'OPTIONS]
     * Gonfle le menu de l'action bar (icône de recherche et option "Tout marquer comme lu").
     */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1001, 0, getString(R.string.action_search))
                .setIcon(R.drawable.ic_search)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        menu.add(0, 2001, 0, getString(R.string.menu_mark_all_read));
        return true;
    }

    /**
     * [GESTION DES CLICS DE MENU]
     * Gère les actions du menu (retour, recherche, tout marquer comme lu).
     */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == 1001) {
            Toasty.info(this, getString(R.string.toast_notification_search), Toasty.LENGTH_SHORT).show();
            return true;
        } else if (item.getItemId() == 2001) {
            notificationRepository.markAllAsRead(sessionManager.getUserId());
            loadNotifications();
            Toasty.success(this, getString(R.string.toast_all_notifications_read), Toasty.LENGTH_SHORT).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
