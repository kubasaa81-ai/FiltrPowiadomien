package pl.filtr.powiadomien;

import android.app.Notification;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashSet;
import java.util.Set;

public class FilterService extends NotificationListenerService {

    static final String PREFS = "filtr";

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;

        String pkg = sbn.getPackageName();
        if (pkg == null || pkg.equals(getPackageName())) return;

        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        // Zapamiętujemy aplikacje, które wysyłają powiadomienia (do listy w ustawieniach)
        Set<String> seen = new HashSet<>(prefs.getStringSet("seen", new HashSet<String>()));
        if (seen.add(pkg)) {
            prefs.edit().putStringSet("seen", seen).apply();
        }

        // Aplikacja niezaznaczona: nic nie robimy
        if (!prefs.getBoolean("on_" + pkg, false)) return;

        String keywordsRaw = prefs.getString("kw_" + pkg, "");
        String text = extractText(sbn.getNotification()).toLowerCase();

        // Zaznaczona, ale bez słów: wszystko blokujemy
        if (keywordsRaw.trim().isEmpty()) {
            cancelNotification(sbn.getKey());
            return;
        }

        // Jeśli treść zawiera którekolwiek słowo, zostawiamy powiadomienie
        for (String kw : keywordsRaw.split(",")) {
            String k = kw.trim().toLowerCase();
            if (!k.isEmpty() && text.contains(k)) return;
        }

        // Brak dopasowania: usuwamy powiadomienie
        cancelNotification(sbn.getKey());
    }

    private String extractText(Notification n) {
        if (n == null || n.extras == null) return "";
        Bundle e = n.extras;
        StringBuilder sb = new StringBuilder();
        append(sb, e.getCharSequence(Notification.EXTRA_TITLE));
        append(sb, e.getCharSequence(Notification.EXTRA_TEXT));
        append(sb, e.getCharSequence(Notification.EXTRA_BIG_TEXT));
        append(sb, e.getCharSequence(Notification.EXTRA_SUB_TEXT));
        return sb.toString();
    }

    private void append(StringBuilder sb, CharSequence cs) {
        if (cs != null) sb.append(cs).append(' ');
    }
}
