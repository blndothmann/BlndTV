package com.blnd.tvlauncher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A light, fast home screen for Android TV / Google TV.
 * - Clock and date at the top, Settings button on the right.
 * - "Favorites" row with big tiles (uses each app's TV banner when it has one).
 * - "All apps" grid.
 * - Hold OK on any app to add it to / remove it from Favorites.
 */
public class MainActivity extends Activity {

    private static final String PREFS = "launcher";
    private static final String KEY_FAV = "favorites";
    private static final int ACCENT = 0xFF00C2A8;
    private static final int TEXT_MAIN = 0xFFFFFFFF;
    private static final int TEXT_SOFT = 0xFFB8C0D9;
    private static final int GRID_COLUMNS = 5;

    /** Apps put in Favorites automatically the first time (matched by name). */
    private static final String[] DEFAULT_FAVORITES = {
            "mytv", "youtube", "netflix", "shahid", "prime video", "live tv"
    };

    private SharedPreferences prefs;
    private LinearLayout favRow;
    private GridLayout allGrid;
    private final List<AppEntry> apps = new ArrayList<>();

    private static class AppEntry {
        String pkg;
        String label;
        Drawable icon;
        Drawable banner;
        Intent launch;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        setContentView(buildUi());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        render();
    }

    @Override
    public void onBackPressed() {
        // This is the home screen: Back does nothing here.
    }

    // ---------------------------------------------------------------- UI

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF0B1020, 0xFF151C36, 0xFF0B1020}));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(56), dp(32), dp(56), dp(32));
        root.setClipChildren(false);
        root.setClipToPadding(false);

        // Header: clock + date on the left, Settings on the right
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout clockCol = new LinearLayout(this);
        clockCol.setOrientation(LinearLayout.VERTICAL);

        TextClock time = new TextClock(this);
        time.setFormat12Hour("h:mm");
        time.setFormat24Hour("HH:mm");
        time.setTextColor(TEXT_MAIN);
        time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 52);
        time.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clockCol.addView(time);

        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, d MMMM");
        date.setFormat24Hour("EEEE, d MMMM");
        date.setTextColor(TEXT_SOFT);
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        clockCol.addView(date);

        header.addView(clockCol);

        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView settings = new TextView(this);
        settings.setText("Settings");
        settings.setTextColor(TEXT_MAIN);
        settings.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        settings.setPadding(dp(24), dp(12), dp(24), dp(12));
        settings.setBackground(tileBackground());
        settings.setFocusable(true);
        settings.setClickable(true);
        settings.setOnClickListener(v -> safeStart(new Intent(Settings.ACTION_SETTINGS)));
        settings.setOnFocusChangeListener(this::onTileFocus);
        header.addView(settings);

        root.addView(header);

        // Favorites row
        root.addView(sectionTitle("Favorites"));
        HorizontalScrollView favScroll = new HorizontalScrollView(this);
        favScroll.setHorizontalScrollBarEnabled(false);
        favScroll.setClipChildren(false);
        favScroll.setClipToPadding(false);
        favScroll.setPadding(dp(4), dp(8), dp(4), dp(8));
        favRow = new LinearLayout(this);
        favRow.setOrientation(LinearLayout.HORIZONTAL);
        favRow.setClipChildren(false);
        favRow.setClipToPadding(false);
        favScroll.addView(favRow);
        root.addView(favScroll);

        TextView hint = new TextView(this);
        hint.setText("Hold OK on any app to add it to or remove it from Favorites");
        hint.setTextColor(0xFF7F88A6);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        root.addView(hint);

        // All apps grid
        root.addView(sectionTitle("All apps"));
        allGrid = new GridLayout(this);
        allGrid.setColumnCount(GRID_COLUMNS);
        allGrid.setClipChildren(false);
        allGrid.setClipToPadding(false);
        allGrid.setPadding(dp(4), dp(8), dp(4), dp(8));
        root.addView(allGrid);

        scroll.addView(root);
        return scroll;
    }

    private TextView sectionTitle(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(TEXT_MAIN);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(28), 0, dp(6));
        return t;
    }

    private StateListDrawable tileBackground() {
        GradientDrawable focused = new GradientDrawable();
        focused.setCornerRadius(dp(14));
        focused.setColor(0xFF26305A);
        focused.setStroke(dp(3), ACCENT);

        GradientDrawable normal = new GradientDrawable();
        normal.setCornerRadius(dp(14));
        normal.setColor(0xFF1A2140);

        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, focused);
        s.addState(new int[]{}, normal);
        return s;
    }

    private void onTileFocus(View v, boolean hasFocus) {
        float scale = hasFocus ? 1.08f : 1f;
        v.animate().scaleX(scale).scaleY(scale).setDuration(140).start();
    }

    private View bigTile(AppEntry e) {
        LinearLayout tile = baseTile(e);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(240), dp(170));
        lp.setMargins(dp(10), dp(6), dp(10), dp(6));
        tile.setLayoutParams(lp);

        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (e.banner != null) {
            img.setImageDrawable(e.banner);
            tile.addView(img, new LinearLayout.LayoutParams(dp(200), dp(112)));
        } else {
            img.setImageDrawable(e.icon);
            tile.addView(img, new LinearLayout.LayoutParams(dp(96), dp(96)));
        }
        tile.addView(label(e.label, 16));
        return tile;
    }

    private View smallTile(AppEntry e) {
        LinearLayout tile = baseTile(e);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = dp(140);
        lp.height = dp(128);
        lp.setMargins(dp(8), dp(8), dp(8), dp(8));
        tile.setLayoutParams(lp);

        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setImageDrawable(e.icon);
        tile.addView(img, new LinearLayout.LayoutParams(dp(60), dp(60)));
        tile.addView(label(e.label, 14));
        return tile;
    }

    private LinearLayout baseTile(AppEntry e) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(10), dp(10), dp(10), dp(10));
        tile.setBackground(tileBackground());
        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setOnClickListener(v -> safeStart(e.launch));
        tile.setOnLongClickListener(v -> {
            toggleFavorite(e);
            return true;
        });
        tile.setOnFocusChangeListener(this::onTileFocus);
        return tile;
    }

    private TextView label(String text, int sp) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(TEXT_MAIN);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(0, dp(8), 0, 0);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    // ---------------------------------------------------------------- Data

    private void loadApps() {
        apps.clear();
        PackageManager pm = getPackageManager();
        Map<String, AppEntry> map = new LinkedHashMap<>();
        addFrom(pm, map, Intent.CATEGORY_LEANBACK_LAUNCHER); // TV apps first
        addFrom(pm, map, Intent.CATEGORY_LAUNCHER);          // phone-style apps too
        apps.addAll(map.values());
        Collections.sort(apps, (a, b) -> a.label.compareToIgnoreCase(b.label));
    }

    private void addFrom(PackageManager pm, Map<String, AppEntry> map, String category) {
        Intent query = new Intent(Intent.ACTION_MAIN);
        query.addCategory(category);
        List<ResolveInfo> list = pm.queryIntentActivities(query, 0);
        for (ResolveInfo ri : list) {
            ActivityInfo ai = ri.activityInfo;
            if (ai == null) continue;
            String pkg = ai.packageName;
            if (pkg.equals(getPackageName()) || map.containsKey(pkg)) continue;

            AppEntry e = new AppEntry();
            e.pkg = pkg;
            e.label = String.valueOf(ri.loadLabel(pm));
            e.icon = ri.loadIcon(pm);
            try {
                e.banner = ai.loadBanner(pm);
                if (e.banner == null && ai.applicationInfo != null) {
                    e.banner = ai.applicationInfo.loadBanner(pm);
                }
            } catch (Exception ignored) {
                e.banner = null;
            }
            e.launch = new Intent(Intent.ACTION_MAIN)
                    .addCategory(category)
                    .setComponent(new ComponentName(pkg, ai.name))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            map.put(pkg, e);
        }
    }

    private Set<String> getFavorites() {
        if (!prefs.contains(KEY_FAV)) {
            Set<String> defaults = new HashSet<>();
            for (AppEntry e : apps) {
                String name = e.label.toLowerCase(Locale.ROOT);
                for (String key : DEFAULT_FAVORITES) {
                    if (name.contains(key)) {
                        defaults.add(e.pkg);
                        break;
                    }
                }
            }
            prefs.edit().putStringSet(KEY_FAV, defaults).apply();
            return defaults;
        }
        // Copy: the set returned by SharedPreferences must not be modified.
        return new HashSet<>(prefs.getStringSet(KEY_FAV, new HashSet<>()));
    }

    private void toggleFavorite(AppEntry e) {
        Set<String> fav = getFavorites();
        String msg;
        if (fav.contains(e.pkg)) {
            fav.remove(e.pkg);
            msg = e.label + " removed from Favorites";
        } else {
            fav.add(e.pkg);
            msg = e.label + " added to Favorites";
        }
        prefs.edit().putStringSet(KEY_FAV, fav).apply();
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        render();
    }

    private void render() {
        favRow.removeAllViews();
        allGrid.removeAllViews();

        Set<String> fav = getFavorites();
        for (AppEntry e : apps) {
            if (fav.contains(e.pkg)) favRow.addView(bigTile(e));
        }
        if (favRow.getChildCount() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No favorites yet");
            empty.setTextColor(TEXT_SOFT);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            empty.setPadding(dp(10), dp(20), dp(10), dp(20));
            favRow.addView(empty);
        }
        for (AppEntry e : apps) {
            allGrid.addView(smallTile(e));
        }

        View first = favRow.getChildAt(0);
        if (first != null && first.isFocusable()) {
            first.requestFocus();
        } else if (allGrid.getChildCount() > 0) {
            allGrid.getChildAt(0).requestFocus();
        }
    }

    // ---------------------------------------------------------------- Helpers

    private void safeStart(Intent intent) {
        try {
            startActivity(intent);
        } catch (Exception ex) {
            Toast.makeText(this, "Can't open this app", Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }
}
