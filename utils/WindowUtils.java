package td.teladoum.baobab.utils;

import android.app.Activity;
import android.view.View;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class WindowUtils {

    /**
     * Configure edge-to-edge window insets for an activity, ensuring headers/toolbars
     * extend edge-to-edge under the status bar without a white trace, while respecting
     * bottom navigation and keyboard (IME) insets.
     */
    public static void setupEdgeToEdge(Activity activity) {
        View mainContainer = activity.findViewById(activity.getResources().getIdentifier("main_container", "id", activity.getPackageName()));
        if (mainContainer == null) {
            mainContainer = activity.findViewById(android.R.id.content);
        }
        if (mainContainer != null) {
            ViewCompat.setOnApplyWindowInsetsListener(mainContainer, (v, insets) -> {
                Insets navBarInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
                Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
                int bottomInset = Math.max(navBarInsets.bottom, imeInsets.bottom);
                // Top padding is set to 0 so the toolbar/header extends seamlessly under the status bar without white trace
                v.setPadding(0, 0, 0, bottomInset);
                return insets;
            });
        }
    }
}
