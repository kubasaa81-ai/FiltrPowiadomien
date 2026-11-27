package pl.filtr.powiadomien;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private static class AppRow {
        String pkg;
        CheckBox box;
        EditText keywords;
    }

    private static class AppInfo {
        String label;
        String pkg;
    }

    private SharedPreferences prefs;
    private final List<AppRow> rows = new ArrayList<>();
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(FilterService.PREFS, Context.MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F3F4F8"));
        root.setPadding(dp(16), dp(16), dp(16), dp(8));

        root.addView(text("Filtr powiadomień", 24, "#2D3436", true));
        root.addView(text("Zaznacz aplikację i wpisz słowa po przecinku. "
                + "Przepuszczane są tylko powiadomienia zawierające którekolwiek słowo. "
                + "Zaznaczona aplikacja bez słów = wszystkie jej powiadomienia są blokowane.",
                14, "#636E72", false));

        status = text("", 14, "#D63031", true);
        root.addView(status);

        Button access = colorButton("1. Daj dostęp do powiadomień", "#6C5CE7");
        access.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(access);

        Button save = colorButton("2. Zapisz ustawienia", "#00B894");
        save.setOnClickListener(v -> {
            saveRules();
            Toast.makeText(this, "Zapisano", Toast.LENGTH_SHORT).show();
        });
        root.addView(save);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        loadApps(list);
        setContentView(root);
    }

    private void loadApps(LinearLayout list) {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(launcher, 0);

        List<AppInfo> apps = new ArrayList<>();
        Set<String> added = new HashSet<>();

        // 1. Aplikacje z launchera
        for (ResolveInfo ri : found) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || !added.add(pkg)) continue;
            AppInfo a = new AppInfo();
            a.pkg = pkg;
            a.label = ri.loadLabel(pm).toString();
            apps.add(a);
        }

        // 2. Aplikacje, które kiedyś wysłały powiadomienie (nawet bez ikony)
        Set<String> notifiers = prefs.getStringSet("seen", new HashSet<String>());
        for (String pkg : notifiers) {
            if (pkg.equals(getPackageName()) || !added.add(pkg)) continue;
            AppInfo a = new AppInfo();
            a.pkg = pkg;
            a.label = labelOf(pm, pkg);
            apps.add(a);
        }

        Collections.sort(apps, (x, y) -> x.label.compareToIgnoreCase(y.label));

        for (AppInfo a : apps) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(roundRect("#FFFFFF", 16));
            card.setPadding(dp(12), dp(8), dp(12), dp(10));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.setMargins(0, dp(8), 0, 0);
            card.setLayoutParams(cardLp);

            AppRow row = new AppRow();
            row.pkg = a.pkg;

            row.box = new CheckBox(this);
            row.box.setText(a.label + "  (" + a.pkg + ")");
            row.box.setTextSize(16);
            row.box.setTextColor(Color.parseColor("#2D3436"));
            row.box.setChecked(prefs.getBoolean("on_" + a.pkg, false));

            row.keywords = new EditText(this);
            row.keywords.setHint("słowa, np. odbi, czeka, paczk");
            row.keywords.setInputType(InputType.TYPE_CLASS_TEXT);
            row.keywords.setText(prefs.getString("kw_" + a.pkg, ""));
            row.keywords.setVisibility(row.box.isChecked() ? View.VISIBLE : View.GONE);

            row.box.setOnCheckedChangeListener((CompoundButton b, boolean checked) ->
                    row.keywords.setVisibility(checked ? View.VISIBLE : View.GONE));

            card.addView(row.box);
            card.addView(row.keywords);
            list.addView(card);
            rows.add(row);
        }
    }

    private String labelOf(PackageManager pm, String pkg) {
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private void saveRules() {
        SharedPreferences.Editor ed = prefs.edit();
        for (AppRow r : rows) {
            ed.putBoolean("on_" + r.pkg, r.box.isChecked());
            ed.putString("kw_" + r.pkg, r.keywords.getText().toString().trim());
        }
        ed.apply();
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveRules();
    }

    @Override
    protected void onResume() {
        super.onResume();
        String enabled = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean ok = enabled != null && enabled.contains(getPackageName());
        status.setText(ok ? "Dostęp do powiadomień: TAK"
                          : "Dostęp do powiadomień: NIE (kliknij przycisk 1)");
        status.setTextColor(Color.parseColor(ok ? "#00B894" : "#D63031"));
    }

    private TextView text(String s, int sp, String color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.parseColor(color));
        if (bold) t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, dp(6), 0, dp(6));
        return t;
    }

    private Button colorButton(String label, String color) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(16);
        b.setMinHeight(dp(52));
        b.setBackground(roundRect(color, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(10), 0, 0);
        b.setLayoutParams(lp);
        return b;
    }

    private GradientDrawable roundRect(String color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor(color));
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
