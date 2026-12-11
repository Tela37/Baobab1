package td.teladoum.baobab.utils;

import android.content.Context;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import td.teladoum.baobab.R;

/**
 * Utilitaire de formatage et de comparaison d'horodatages.
 * Permet de vérifier si une date se situe dans une fenêtre temporelle (ex: stories éphémères de 24h).
 */
public class TimeUtils {

    public static boolean isWithinHours(String dateTimeStr, long hoursLimit) {
        if (dateTimeStr == null || dateTimeStr.trim().isEmpty()) {
            return true;
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = sdf.parse(dateTimeStr);
            if (date == null) return true;

            long diffMillis = System.currentTimeMillis() - date.getTime();
            long limitMillis = hoursLimit * 3600 * 1000L;

            return diffMillis <= limitMillis;
        } catch (Exception e) {
            return true;
        }
    }

    public static String getCurrentLocalDateTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        sdf.setTimeZone(java.util.TimeZone.getDefault());
        return sdf.format(new Date());
    }

    public static String getRemainingTimeText(String dateTimeStr) {
        return getRemainingTimeText(null, dateTimeStr);
    }

    public static String getRemainingTimeText(Context context, String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.trim().isEmpty()) {
            return "";
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = sdf.parse(dateTimeStr);
            if (date == null) return "";

            long diffMillis = System.currentTimeMillis() - date.getTime();
            long total24hMillis = 24 * 3600 * 1000L;
            long remainingMillis = total24hMillis - diffMillis;

            if (remainingMillis <= 0) {
                return context != null ? context.getString(R.string.time_expired) : "Expirée";
            }

            long hours = remainingMillis / (3600 * 1000L);
            long minutes = (remainingMillis % (3600 * 1000L)) / (60 * 1000L);

            if (hours > 0) {
                return context != null ? context.getString(R.string.time_hours_remaining_format, hours) : (hours + "h restantes");
            } else {
                return context != null ? context.getString(R.string.time_minutes_remaining_format, minutes) : (minutes + "m restantes");
            }
        } catch (Exception e) {
            return "";
        }
    }
}
