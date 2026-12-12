package com.maxwel.glasshome;

import android.animation.ArgbEvaluator;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Glass Home: a clean, dark Android TV home screen.
 * Layout: greeting + clock + date (top left), Inputs / network / Settings pills (top right),
 * the focused app's name, a rounded dock band holding the first row of apps, and a grid below.
 * The first COLS apps of the saved order are the dock, so Move works across dock and grid.
 */
public class MainActivity extends Activity {

    static final int COLS = 4;
    static final float FOCUS_SCALE = 1.08f;
    static final List<String> PREFERRED = Arrays.asList(
            "com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "com.google.android.youtube.tv",
            "com.disney.disneyplus", "io.gh.reisxd.tizentube.cobalt", "app.netmirror.newtv",
            "app.cricfy.tv", "com.android.vending", "com.esaba.downloader");
    static final Set<String> KEEP_SYSTEM = new HashSet<>(Arrays.asList(
            "com.cvte.tv.setting", "com.cvte.tv.media", "com.huanglong.miracast",
            "com.maxhub.screenshare.server.tv"));

    static class App {
        String pkg, label;
        ComponentName comp;
        Intent intent;
        boolean leanback, system, settings, autoHide;
        Bitmap art;
        int color;
    }

    final Handler ui = new Handler(Looper.getMainLooper());
    final ExecutorService io = Executors.newSingleThreadExecutor();
    SharedPreferences prefs;

    float dens;
    int screenW, screenH, outer, bandPadV, bandPadH, gap, tileW, tileH, rowPitch;
    int titleY, bandY, bandH, gridY0, contentH;

    FrameLayout root, content, overlay;
    View glowView;
    GradientDrawable glow;
    int glowColor = 0xFF202030;
    ValueAnimator glowAnim;
    LinearLayout band, gridBox, menuCard;
    TextView greeting, clock, ampm, dateView, title, pillInputs, pillNet, pillSettings;
    LinearLayout quoteBox;
    TextView quoteText, quoteAuthor;
    int quoteIndex = -1;

    static final String[][] QUOTES = {
            {"The best time to plant a tree was twenty years ago. The second best time is now.", "Proverb"},
            {"It does not matter how slowly you go as long as you do not stop.", "Confucius"},
            {"A journey of a thousand miles begins with a single step.", "Lao Tzu"},
            {"Well done is better than well said.", "Benjamin Franklin"},
            {"The secret of getting ahead is getting started.", "Mark Twain"},
            {"We suffer more often in imagination than in reality.", "Seneca"},
            {"Luck is what happens when preparation meets opportunity.", "Seneca"},
            {"The happiness of your life depends upon the quality of your thoughts.", "Marcus Aurelius"},
            {"Waste no more time arguing what a good man should be. Be one.", "Marcus Aurelius"},
            {"You have power over your mind, not outside events. Realize this, and you will find strength.", "Marcus Aurelius"},
            {"Knowing yourself is the beginning of all wisdom.", "Aristotle"},
            {"We are what we repeatedly do. Excellence, then, is not an act, but a habit.", "Will Durant"},
            {"What you do today can improve all your tomorrows.", "Ralph Marston"},
            {"Do what you can, with what you have, where you are.", "Theodore Roosevelt"},
            {"Believe you can and you're halfway there.", "Theodore Roosevelt"},
            {"Go confidently in the direction of your dreams. Live the life you have imagined.", "Henry David Thoreau"},
            {"What lies behind us and what lies before us are tiny matters compared to what lies within us.", "Ralph Waldo Emerson"},
            {"Nothing great was ever achieved without enthusiasm.", "Ralph Waldo Emerson"},
            {"It always seems impossible until it's done.", "Nelson Mandela"},
            {"Education is the most powerful weapon which you can use to change the world.", "Nelson Mandela"},
            {"If you want to go fast, go alone. If you want to go far, go together.", "African proverb"},
            {"Smooth seas do not make skillful sailors.", "African proverb"},
            {"Little by little, a little becomes a lot.", "Tanzanian proverb"},
            {"Haba na haba hujaza kibaba.", "Swahili proverb"},
            {"Energy and persistence conquer all things.", "Benjamin Franklin"},
            {"An investment in knowledge pays the best interest.", "Benjamin Franklin"},
            {"The only way to do great work is to love what you do.", "Steve Jobs"},
            {"Simplicity is the ultimate sophistication.", "Leonardo da Vinci"},
            {"Whether you think you can, or you think you can't, you're right.", "Henry Ford"},
            {"Quality means doing it right when no one is looking.", "Henry Ford"},
            {"The future depends on what you do today.", "Mahatma Gandhi"},
            {"Be the change that you wish to see in the world.", "Mahatma Gandhi"},
            {"Act as if what you do makes a difference. It does.", "William James"},
            {"In the middle of every difficulty lies opportunity.", "Albert Einstein"},
            {"Life is like riding a bicycle. To keep your balance you must keep moving.", "Albert Einstein"},
            {"Fortune favours the bold.", "Virgil"},
            {"He who has a why to live can bear almost any how.", "Friedrich Nietzsche"},
            {"Patience is bitter, but its fruit is sweet.", "Jean-Jacques Rousseau"},
            {"Start where you are. Use what you have. Do what you can.", "Arthur Ashe"},
            {"Dream big and dare to fail.", "Norman Vaughan"},
    };

    final Runnable quoteTick = new Runnable() {
        @Override public void run() { nextQuote(true); ui.postDelayed(this, 45_000); }
    };

    List<App> all = new ArrayList<>();
    List<App> shown = new ArrayList<>();
    final List<View> tiles = new ArrayList<>();
    App titleApp;
    String focusPkg;
    int focusedIndex = 0, movingIndex = -1, currentRow = -1, lastTile = 0;
    ObjectAnimator wiggle;
    boolean loading, pendingReload, receiverOn;
    ConnectivityManager cm;
    ConnectivityManager.NetworkCallback netCb;

    final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { reload(); }
    };

    final Runnable tick = new Runnable() {
        @Override public void run() { updateClock(); ui.postDelayed(this, 10_000); }
    };

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("home_v2", MODE_PRIVATE);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        dens = dm.density;
        screenW = Math.max(dm.widthPixels, dm.heightPixels);
        screenH = Math.min(dm.widthPixels, dm.heightPixels);

        outer = dp(72);
        bandPadV = dp(14);
        bandPadH = dp(22);
        gap = dp(40);
        tileW = (screenW - 2 * outer - 2 * bandPadH - (COLS - 1) * gap) / COLS;
        tileH = tileW * 9 / 16;
        rowPitch = tileH + dp(64);
        titleY = (int) (screenH * 0.50f);
        bandY = titleY + dp(78);
        bandH = tileH + 2 * bandPadV;
        gridY0 = bandY + bandH + dp(30);

        buildUi();
        setContentView(root);
        immersive();

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);
        receiverOn = true;

        cm = getSystemService(ConnectivityManager.class);
        try {
            netCb = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network n) { ui.post(MainActivity.this::updateNet); }
                @Override public void onLost(Network n) { ui.post(MainActivity.this::updateNet); }
                @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) {
                    ui.post(MainActivity.this::updateNet);
                }
            };
            cm.registerDefaultNetworkCallback(netCb);
        } catch (Exception e) {
            netCb = null;
        }
        updateNet();
        reload();
    }

    @Override protected void onResume() {
        super.onResume();
        immersive();
        ui.removeCallbacks(tick);
        tick.run();
        ui.removeCallbacks(quoteTick);
        if (quoteIndex < 0) nextQuote(false);
        ui.postDelayed(quoteTick, 45_000);
        resetIdle();
        updateNet();
    }

    @Override protected void onPause() {
        super.onPause();
        ui.removeCallbacks(tick);
        ui.removeCallbacks(quoteTick);
        ui.removeCallbacks(idleTick);
    }

    // Screensaver after the home screen sits idle.
    static final long IDLE_MS = 2 * 60_000;
    final Runnable idleTick = this::startScreensaver;

    void resetIdle() {
        ui.removeCallbacks(idleTick);
        ui.postDelayed(idleTick, IDLE_MS);
    }

    void startScreensaver() {
        if (overlay.getVisibility() == View.VISIBLE) hideOverlay(false);
        endMove();
        try {
            startActivity(new Intent(this, ScreensaverActivity.class));
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        } catch (Exception ignored) {
        }
    }

    void nextQuote(boolean animate) {
        int n = QUOTES.length;
        int next = (int) (Math.random() * n);
        if (n > 1 && next == quoteIndex) next = (next + 1) % n;
        quoteIndex = next;
        final String[] q = QUOTES[next];
        if (!animate) {
            quoteText.setText("“" + q[0] + "”");
            quoteAuthor.setText(q[1].toUpperCase(Locale.getDefault()));
            return;
        }
        quoteBox.animate().alpha(0f).translationY(-dp(6)).setDuration(500).withEndAction(() -> {
            quoteText.setText("“" + q[0] + "”");
            quoteAuthor.setText(q[1].toUpperCase(Locale.getDefault()));
            quoteBox.setTranslationY(dp(6));
            quoteBox.animate().alpha(1f).translationY(0f).setDuration(700)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }).start();
    }

    @Override protected void onDestroy() {
        if (receiverOn) unregisterReceiver(pkgReceiver);
        if (netCb != null) try { cm.unregisterNetworkCallback(netCb); } catch (Exception ignored) { }
        io.shutdownNow();
        super.onDestroy();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (overlay.getVisibility() == View.VISIBLE) hideOverlay(false);
        endMove();
        if (!tiles.isEmpty()) focusIndex(0);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    // ------------------------------------------------------------------ UI build

    void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        // Ambient glow in the focused app's colour.
        glow = new GradientDrawable();
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glow.setGradientCenter(0.30f, 0.46f);
        glow.setGradientRadius(screenW * 0.62f);
        glow.setColors(glowColors(glowColor));
        glowView = new View(this);
        glowView.setBackground(glow);
        root.addView(glowView, match());

        // Scrolling content: title, dock band, grid.
        content = new FrameLayout(this);
        content.setClipChildren(false);
        content.setClipToPadding(false);
        root.addView(content, new FrameLayout.LayoutParams(-1, screenH));

        title = text("", 50, Color.WHITE, Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setLetterSpacing(-0.01f);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(screenW - 2 * outer, -2);
        tlp.leftMargin = outer + dp(8);
        tlp.topMargin = titleY;
        content.addView(title, tlp);

        // Rotating quote in the open space between the header and the app title.
        quoteBox = new LinearLayout(this);
        quoteBox.setOrientation(LinearLayout.VERTICAL);
        View bar = new View(this);
        bar.setBackgroundColor(0x66FFFFFF);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp(36), Math.max(1, dp(2)));
        barLp.bottomMargin = dp(16);
        quoteBox.addView(bar, barLp);
        quoteText = text("", 24, 0xF2FFFFFF, Typeface.create("serif", Typeface.ITALIC));
        quoteText.setLineSpacing(dp(4), 1f);
        quoteText.setMaxLines(3);
        quoteText.setEllipsize(TextUtils.TruncateAt.END);
        quoteBox.addView(quoteText, new LinearLayout.LayoutParams(-1, -2));
        quoteAuthor = text("", 12, 0xFFA0A0A8, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        quoteAuthor.setLetterSpacing(0.22f);
        LinearLayout.LayoutParams qaLp = new LinearLayout.LayoutParams(-2, -2);
        qaLp.topMargin = dp(12);
        quoteBox.addView(quoteAuthor, qaLp);
        FrameLayout.LayoutParams qlp = new FrameLayout.LayoutParams((int) (screenW * 0.58f), -2);
        qlp.leftMargin = outer + dp(8);
        qlp.topMargin = (int) (screenH * 0.235f);
        content.addView(quoteBox, qlp);

        band = new LinearLayout(this);
        band.setOrientation(LinearLayout.HORIZONTAL);
        band.setClipChildren(false);
        band.setClipToPadding(false);
        band.setPadding(bandPadH, bandPadV, bandPadH, bandPadV);
        GradientDrawable bandBg = rounded(dp(26), 0xCC141418);
        bandBg.setStroke(Math.max(1, dp(1)), 0x1FFFFFFF);
        band.setBackground(bandBg);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(screenW - 2 * outer, bandH);
        blp.leftMargin = outer;
        blp.topMargin = bandY;
        content.addView(band, blp);

        gridBox = new LinearLayout(this);
        gridBox.setOrientation(LinearLayout.VERTICAL);
        gridBox.setClipChildren(false);
        gridBox.setClipToPadding(false);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(-1, -2);
        glp.topMargin = gridY0;
        content.addView(gridBox, glp);

        // Fade content out underneath the header.
        View mask = new View(this);
        mask.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF000000, 0xF2000000, 0x00000000}));
        root.addView(mask, new FrameLayout.LayoutParams(-1, dp(205)));

        root.addView(buildHeader(), new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        buildOverlay();
    }

    View buildHeader() {
        FrameLayout h = new FrameLayout(this);
        h.setPadding(outer + dp(8), dp(44), outer, 0);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        greeting = text("", 13, 0xFF9A9AA2, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        greeting.setLetterSpacing(0.20f);
        left.addView(greeting);

        LinearLayout clockRow = new LinearLayout(this);
        clockRow.setOrientation(LinearLayout.HORIZONTAL);
        clockRow.setGravity(Gravity.CENTER_VERTICAL);
        clock = text("", 58, Color.WHITE, Typeface.create("sans-serif-thin", Typeface.NORMAL));
        clock.setIncludeFontPadding(false);
        clockRow.addView(clock);
        ampm = text("", 17, 0xFFD0D0D6, Typeface.create("sans-serif", Typeface.NORMAL));
        ampm.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
        alp.leftMargin = dp(10);
        alp.topMargin = dp(14);
        clockRow.addView(ampm, alp);
        View div = new View(this);
        div.setBackgroundColor(0xFF3A3A40);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Math.max(1, dp(1)), dp(34));
        dlp.leftMargin = dp(22);
        dlp.rightMargin = dp(22);
        dlp.topMargin = dp(8);
        clockRow.addView(div, dlp);
        dateView = text("", 16, 0xFFB4B4BC, Typeface.create("sans-serif", Typeface.NORMAL));
        dateView.setLetterSpacing(0.16f);
        LinearLayout.LayoutParams dvl = new LinearLayout.LayoutParams(-2, -2);
        dvl.topMargin = dp(8);
        clockRow.addView(dateView, dvl);
        LinearLayout.LayoutParams crl = new LinearLayout.LayoutParams(-2, -2);
        crl.topMargin = dp(6);
        left.addView(clockRow, crl);
        h.addView(left, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.HORIZONTAL);
        right.setGravity(Gravity.CENTER_VERTICAL);
        right.setClipChildren(false);
        right.setClipToPadding(false);
        h.setClipChildren(false);
        h.setClipToPadding(false);
        pillInputs = topPill("Inputs", "ic_input");
        pillNet = topPill("Wi-Fi", "ic_wifi");
        pillSettings = topPill("Settings", "ic_settings");
        pillInputs.setOnClickListener(v -> openInputs());
        pillNet.setOnClickListener(v -> openSettings(Settings.ACTION_WIFI_SETTINGS));
        pillSettings.setOnClickListener(v -> openSettings(Settings.ACTION_SETTINGS));
        pillSettings.setOnLongClickListener(v -> { showLauncherMenu(); return true; });
        right.addView(pillInputs, pillLp(false));
        right.addView(pillNet, pillLp(true));
        right.addView(pillSettings, pillLp(true));
        FrameLayout.LayoutParams rl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        rl.topMargin = dp(26);
        h.addView(right, rl);
        return h;
    }

    LinearLayout.LayoutParams pillLp(boolean margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(46));
        if (margin) lp.leftMargin = dp(12);
        return lp;
    }

    TextView topPill(String s, String icon) {
        TextView t = text(s, 15, Color.WHITE, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(18), 0, dp(20), 0);
        t.setFocusable(true);
        t.setClickable(true);
        t.setSingleLine(true);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, rounded(dp(23), 0xFFFFFFFF));
        GradientDrawable n = rounded(dp(23), 0xB31C1C21);
        n.setStroke(Math.max(1, dp(1)), 0x2EFFFFFF);
        sl.addState(new int[]{}, n);
        t.setBackground(sl);
        ColorStateList cs = new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{0xFF111114, 0xFFFFFFFF});
        t.setTextColor(cs);
        t.setCompoundDrawablePadding(dp(10));
        setPillIcon(t, icon);
        t.setOnFocusChangeListener((v, has) -> {
            v.animate().scaleX(has ? 1.06f : 1f).scaleY(has ? 1.06f : 1f).setDuration(160).start();
            if (has) {
                focusedIndex = -1;
                scrollToRow(0);
            }
        });
        return t;
    }

    void setPillIcon(TextView t, String icon) {
        int id = getResources().getIdentifier(icon, "drawable", getPackageName());
        if (id == 0) return;
        Drawable d = getDrawable(id).mutate();
        d.setBounds(0, 0, dp(20), dp(20));
        d.setTintList(t.getTextColors());
        t.setCompoundDrawablesRelative(d, null, null, null);
    }

    void buildOverlay() {
        overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xC4000000);
        overlay.setVisibility(View.GONE);
        overlay.setClickable(true);
        menuCard = new LinearLayout(this);
        menuCard.setOrientation(LinearLayout.VERTICAL);
        menuCard.setPadding(dp(30), dp(30), dp(30), dp(26));
        menuCard.setClipToPadding(false);
        menuCard.setClipChildren(false);
        GradientDrawable cardBg = rounded(dp(28), 0xF7141418);
        cardBg.setStroke(Math.max(1, dp(1)), 0x24FFFFFF);
        menuCard.setBackground(cardBg);
        menuCard.setElevation(dp(40));
        overlay.addView(menuCard, new FrameLayout.LayoutParams(dp(460), -2, Gravity.CENTER));
        root.addView(overlay, match());
    }

    // ------------------------------------------------------------------ dock + grid

    void buildGrid() {
        stopWiggle();
        band.removeAllViews();
        gridBox.removeAllViews();
        tiles.clear();
        int n = shown.size();
        for (int i = 0; i < Math.min(COLS, n); i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tileW, tileH);
            lp.leftMargin = i == 0 ? 0 : gap;
            band.addView(makeCell(shown.get(i), i, false), lp);
        }
        int gridCount = Math.max(0, n - COLS);
        int rows = (gridCount + COLS - 1) / COLS;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setClipChildren(false);
            row.setClipToPadding(false);
            row.setPadding(outer + bandPadH, 0, outer + bandPadH, 0);
            gridBox.addView(row, new LinearLayout.LayoutParams(-1, rowPitch));
            for (int c = 0; c < COLS; c++) {
                int idx = COLS + r * COLS + c;
                if (idx >= n) break;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tileW, rowPitch);
                lp.leftMargin = c == 0 ? 0 : gap;
                row.addView(makeCell(shown.get(idx), idx, true), lp);
            }
        }
        contentH = gridY0 + rows * rowPitch + dp(60);
        content.getLayoutParams().height = Math.max(contentH, screenH);
        content.requestLayout();
    }

    View makeCell(final App a, final int idx, boolean withLabel) {
        final LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setClipChildren(false);
        cell.setClipToPadding(false);

        final FrameLayout tile = new FrameLayout(this);
        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setLongClickable(true);
        final float radius = dp(14);
        tile.setOutlineProvider(round(radius));
        tile.setClipToOutline(true);
        tile.setElevation(dp(2));
        tile.setBackgroundColor(a.color);
        tile.setContentDescription(a.label);

        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setImageBitmap(a.art);
        tile.addView(img, match());

        // Glass highlight: bright top sheen + crisp white rim, shown on focus.
        final FrameLayout glass = new FrameLayout(this);
        View sheen = new View(this);
        sheen.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x40FFFFFF, 0x0DFFFFFF, 0x00FFFFFF}));
        glass.addView(sheen, new FrameLayout.LayoutParams(-1, tileH / 2));
        View rim = new View(this);
        GradientDrawable rimD = new GradientDrawable();
        rimD.setCornerRadius(radius);
        rimD.setColor(Color.TRANSPARENT);
        rimD.setStroke(dp(3), 0xFFFFFFFF);
        rim.setBackground(rimD);
        glass.addView(rim, match());
        glass.setAlpha(0f);
        tile.addView(glass, match());

        cell.addView(tile, new LinearLayout.LayoutParams(tileW, tileH));

        final TextView label;
        if (withLabel) {
            label = text(a.label, 15, Color.WHITE, Typeface.create("sans-serif-medium", Typeface.NORMAL));
            label.setGravity(Gravity.CENTER_HORIZONTAL);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setAlpha(0f);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
            llp.topMargin = dp(14);
            cell.addView(label, llp);
        } else {
            label = null;
        }

        if (Build.VERSION.SDK_INT >= 28) {
            tile.setOutlineAmbientShadowColor(a.color);
            tile.setOutlineSpotShadowColor(a.color);
        }

        tile.setOnFocusChangeListener((v, has) -> {
            View parent = (View) cell.getParent();
            if (has) {
                focusedIndex = idx;
                lastTile = idx;
                focusPkg = a.pkg;
                v.animate().scaleX(FOCUS_SCALE).scaleY(FOCUS_SCALE).translationZ(dp(22))
                        .setDuration(260).setInterpolator(new OvershootInterpolator(1.6f)).start();
                glass.animate().alpha(1f).setDuration(160).start();
                cell.setTranslationZ(1f);
                if (parent != null) parent.setTranslationZ(1f);
                if (label != null) label.animate().alpha(1f).translationY(dp(6)).setDuration(200).start();
                showApp(a);
                scrollToRow(idx < COLS ? 0 : 1 + (idx - COLS) / COLS);
            } else {
                v.animate().scaleX(1f).scaleY(1f).translationZ(0f).setDuration(180)
                        .setInterpolator(new DecelerateInterpolator()).start();
                glass.animate().alpha(0f).setDuration(140).start();
                cell.setTranslationZ(0f);
                if (parent != null) parent.setTranslationZ(0f);
                if (label != null) label.animate().alpha(0f).translationY(0f).setDuration(140).start();
            }
        });
        tile.setOnClickListener(v -> { if (movingIndex < 0) launch(a, v); });
        tile.setOnLongClickListener(v -> {
            if (movingIndex < 0) showOptions(a);
            return true;
        });
        tile.setOnKeyListener((v, code, e) -> {
            if (code == KeyEvent.KEYCODE_MENU) {
                if (e.getAction() == KeyEvent.ACTION_UP && movingIndex < 0) showOptions(a);
                return true;
            }
            return false;
        });
        tiles.add(tile);
        return cell;
    }

    void scrollToRow(int r) {
        if (r == currentRow) return;
        currentRow = r;
        float target = 0;
        if (r > 0) {
            target = -(gridY0 + (r - 1) * rowPitch - dp(400));
            float min = -(contentH - screenH);
            if (target < min) target = min;
            if (target > 0) target = 0;
        }
        content.animate().translationY(target).setDuration(380)
                .setInterpolator(new DecelerateInterpolator(2.2f)).start();
        if (movingIndex < 0) title.animate().alpha(r == 0 ? 1f : 0f).setDuration(r == 0 ? 320 : 160).start();
    }

    void focusIndex(int idx) {
        if (tiles.isEmpty()) return;
        idx = Math.max(0, Math.min(idx, tiles.size() - 1));
        tiles.get(idx).requestFocus();
    }

    // ------------------------------------------------------------------ title / glow / header

    void showApp(App a) {
        if (a == titleApp) return;
        titleApp = a;
        if (movingIndex < 0) {
            title.setText(a.label);
            title.setAlpha(0f);
            title.setTranslationY(dp(6));
            title.animate().alpha(currentRow > 0 ? 0f : 1f).translationY(0f).setDuration(260)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }

        final int to = shade(a.color, 1.1f, 0.62f);
        if (glowAnim != null) glowAnim.cancel();
        glowAnim = ValueAnimator.ofObject(new ArgbEvaluator(), glowColor, to);
        glowAnim.setDuration(450);
        glowAnim.addUpdateListener(an -> {
            glowColor = (int) an.getAnimatedValue();
            glow.setColors(glowColors(glowColor));
        });
        glowAnim.start();
    }

    static int[] glowColors(int c) {
        return new int[]{(c & 0x00FFFFFF) | 0xA6000000, (c & 0x00FFFFFF) | 0x38000000, 0x00000000};
    }

    void updateClock() {
        Date now = new Date();
        boolean h24 = DateFormat.is24HourFormat(this);
        clock.setText(DateFormat.format(h24 ? "HH:mm" : "h:mm", now));
        ampm.setText(h24 ? "" : DateFormat.format("a", now).toString().toUpperCase(Locale.getDefault()));
        ampm.setVisibility(h24 ? View.GONE : View.VISIBLE);
        dateView.setText(DateFormat.format("EEEE  d MMMM", now).toString().toUpperCase(Locale.getDefault()));
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        greeting.setText(h < 5 ? "GOOD NIGHT" : h < 12 ? "GOOD MORNING" : h < 17 ? "GOOD AFTERNOON"
                : h < 22 ? "GOOD EVENING" : "GOOD NIGHT");
    }

    void updateNet() {
        String label = "Offline", icon = "ic_offline";
        try {
            Network n = cm.getActiveNetwork();
            NetworkCapabilities c = n == null ? null : cm.getNetworkCapabilities(n);
            if (c != null) {
                if (c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                    label = "Ethernet";
                    icon = "ic_ethernet";
                } else if (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    label = "Wi-Fi";
                    icon = "ic_wifi";
                } else {
                    label = "Online";
                    icon = "ic_wifi";
                }
            }
        } catch (Exception ignored) {
        }
        if (pillNet != null) {
            pillNet.setText(label);
            setPillIcon(pillNet, icon);
        }
    }

    // ------------------------------------------------------------------ data

    void reload() {
        if (loading) {
            pendingReload = true;
            return;
        }
        loading = true;
        io.execute(() -> {
            final List<App> list = loadApps();
            ui.post(() -> {
                loading = false;
                if (isDestroyed()) return;
                all = list;
                titleApp = null;
                applyOrder();
                buildGrid();
                restoreFocus();
                if (pendingReload) {
                    pendingReload = false;
                    reload();
                }
            });
        });
    }

    List<App> loadApps() {
        PackageManager pm = getPackageManager();
        LinkedHashMap<String, App> map = new LinkedHashMap<>();
        try {
            Intent lb = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(lb, 0)) addApp(pm, map, ri, true);
            Intent l = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(l, 0)) addApp(pm, map, ri, false);
            Intent si = new Intent(Settings.ACTION_SETTINGS);
            ResolveInfo sr = pm.resolveActivity(si, 0);
            String settingsPkg = sr != null && sr.activityInfo != null ? sr.activityInfo.packageName : "";
            if (sr != null && sr.activityInfo != null && !map.containsKey(settingsPkg)) {
                App a = addApp(pm, map, sr, false);
                if (a != null) {
                    a.intent = si;
                    a.label = "Settings";
                }
            }
            for (App a : map.values()) {
                if (a.pkg.equals(settingsPkg)) {
                    a.settings = true;
                    a.autoHide = false;
                }
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>(map.values());
    }

    App addApp(PackageManager pm, Map<String, App> map, ResolveInfo ri, boolean leanback) {
        if (ri.activityInfo == null) return null;
        String pkg = ri.activityInfo.packageName;
        if (pkg.equals(getPackageName()) || map.containsKey(pkg)) return null;
        try {
            App a = new App();
            a.pkg = pkg;
            a.leanback = leanback;
            a.comp = new ComponentName(pkg, ri.activityInfo.name);
            CharSequence lab = ri.loadLabel(pm);
            a.label = lab == null ? pkg : lab.toString().trim();
            ApplicationInfo ai = ri.activityInfo.applicationInfo;
            a.system = (ai.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            a.autoHide = a.system && !leanback && !KEEP_SYSTEM.contains(pkg);
            Drawable banner = ri.activityInfo.loadBanner(pm);
            if (banner == null) banner = ai.loadBanner(pm);
            Drawable icon = ri.loadIcon(pm);
            a.art = makeArt(banner, icon);
            a.color = dominant(a.art);
            map.put(pkg, a);
            return a;
        } catch (Throwable t) {
            return null;
        }
    }

    void applyOrder() {
        Set<String> hidden = hiddenSet();
        Map<String, App> byPkg = new HashMap<>();
        for (App a : all) byPkg.put(a.pkg, a);
        List<App> list = new ArrayList<>();
        for (String p : prefs.getString("order", "").split(",")) {
            App a = byPkg.get(p);
            if (a != null && !hidden.contains(p) && !list.contains(a)) list.add(a);
        }
        List<App> rest = new ArrayList<>();
        App settings = null;
        for (App a : all) {
            if (list.contains(a) || hidden.contains(a.pkg)) continue;
            if (a.settings) settings = a;
            else rest.add(a);
        }
        Collections.sort(rest, (x, y) -> {
            int px = PREFERRED.indexOf(x.pkg), py = PREFERRED.indexOf(y.pkg);
            if (px < 0) px = 999;
            if (py < 0) py = 999;
            if (px != py) return px - py;
            if (x.leanback != y.leanback) return x.leanback ? -1 : 1;
            return x.label.compareToIgnoreCase(y.label);
        });
        int insertAt = list.size();
        if (!list.isEmpty() && list.get(list.size() - 1).settings) insertAt = list.size() - 1;
        list.addAll(insertAt, rest);
        if (settings != null) list.add(settings);
        shown = list;
    }

    void saveOrder() {
        StringBuilder sb = new StringBuilder();
        for (App a : shown) {
            if (sb.length() > 0) sb.append(',');
            sb.append(a.pkg);
        }
        prefs.edit().putString("order", sb.toString()).apply();
    }

    Set<String> hiddenSet() {
        Set<String> h = new HashSet<>(prefs.getStringSet("hidden", Collections.<String>emptySet()));
        Set<String> un = prefs.getStringSet("unhidden", Collections.<String>emptySet());
        for (App a : all) if (a.autoHide && !un.contains(a.pkg)) h.add(a.pkg);
        return h;
    }

    void restoreFocus() {
        if (shown.isEmpty()) {
            title.setText("No apps found");
            return;
        }
        int idx = 0;
        if (focusPkg != null) {
            for (int i = 0; i < shown.size(); i++) {
                if (shown.get(i).pkg.equals(focusPkg)) {
                    idx = i;
                    break;
                }
            }
        }
        final int fi = idx;
        showApp(shown.get(fi));
        content.post(() -> focusIndex(fi));
    }

    void rebuildAndFocus(App a) {
        saveOrder();
        titleApp = null;
        buildGrid();
        int i = shown.indexOf(a);
        focusIndex(i < 0 ? 0 : i);
    }

    // ------------------------------------------------------------------ actions

    void launch(App a, View from) {
        Intent i;
        if (a.intent != null) {
            i = new Intent(a.intent);
        } else {
            i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(a.leanback ? Intent.CATEGORY_LEANBACK_LAUNCHER : Intent.CATEGORY_LAUNCHER);
            i.setComponent(a.comp);
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        Bundle opts = null;
        if (from != null) {
            opts = ActivityOptions.makeScaleUpAnimation(from, 0, 0, from.getWidth(), from.getHeight()).toBundle();
        }
        try {
            startActivity(i, opts);
        } catch (Exception ex) {
            try {
                Intent alt = getPackageManager().getLeanbackLaunchIntentForPackage(a.pkg);
                if (alt == null) alt = getPackageManager().getLaunchIntentForPackage(a.pkg);
                if (alt == null) throw ex;
                alt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(alt);
            } catch (Exception ex2) {
                Toast.makeText(this, "Can't open " + a.label, Toast.LENGTH_SHORT).show();
            }
        }
    }

    void openInputs() {
        Intent i = new Intent().setComponent(new ComponentName("com.cvte.tv.globalui",
                "com.cvte.tv.globalui.InputSourceActivity")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("alliance://start_signal"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e2) {
                Toast.makeText(this, "Inputs aren't available on this TV", Toast.LENGTH_SHORT).show();
            }
        }
    }

    void openSettings(String action) {
        try {
            startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e2) {
                Toast.makeText(this, "Settings aren't available", Toast.LENGTH_SHORT).show();
            }
        }
    }

    void showOptions(final App a) {
        final int idx = shown.indexOf(a);
        List<String> labels = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        labels.add("Open");
        acts.add(() -> launch(a, null));
        if (idx >= COLS) {
            labels.add("Add to Dock");
            acts.add(() -> {
                shown.remove(a);
                shown.add(COLS - 1, a);
                rebuildAndFocus(a);
            });
        } else if (shown.size() > COLS) {
            labels.add("Remove from Dock");
            acts.add(() -> {
                shown.remove(a);
                shown.add(Math.min(COLS, shown.size()), a);
                rebuildAndFocus(a);
            });
        }
        labels.add("Move");
        acts.add(() -> startMove(shown.indexOf(a)));
        labels.add("Hide from Home");
        acts.add(() -> hide(a));
        labels.add("App Info");
        acts.add(() -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + a.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) {
                Toast.makeText(this, "App info isn't available on this TV", Toast.LENGTH_SHORT).show();
            }
        });
        if (!a.system) {
            labels.add("Uninstall");
            acts.add(() -> {
                try {
                    startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception e) {
                    Toast.makeText(this, "Can't uninstall " + a.label, Toast.LENGTH_SHORT).show();
                }
            });
        }
        labels.add("Cancel");
        acts.add(null);
        openMenu(a.label, a.art, labels, acts);
    }

    void showLauncherMenu() {
        List<String> labels = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        Set<String> hidden = hiddenSet();
        labels.add("Hidden Apps (" + hidden.size() + ")");
        acts.add(this::showHidden);
        labels.add("Reset App Order");
        acts.add(() -> {
            prefs.edit().remove("order").apply();
            applyOrder();
            titleApp = null;
            buildGrid();
            focusIndex(0);
        });
        labels.add("TV Settings");
        acts.add(() -> {
            Intent i = getPackageManager().getLaunchIntentForPackage("com.cvte.tv.setting");
            if (i != null) {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } else {
                openSettings(Settings.ACTION_SETTINGS);
            }
        });
        labels.add("Start Screensaver");
        acts.add(this::startScreensaver);
        labels.add("Choose Default Home");
        acts.add(() -> openSettings(Settings.ACTION_HOME_SETTINGS));
        labels.add("Cancel");
        acts.add(null);
        openMenu("Glass Home", null, labels, acts);
    }

    void showHidden() {
        Set<String> hidden = hiddenSet();
        List<String> labels = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        for (final App a : all) {
            if (!hidden.contains(a.pkg)) continue;
            labels.add("Show  " + a.label);
            acts.add(() -> unhide(a));
        }
        if (labels.isEmpty()) {
            Toast.makeText(this, "No hidden apps", Toast.LENGTH_SHORT).show();
            return;
        }
        labels.add("Cancel");
        acts.add(null);
        openMenu("Hidden Apps", null, labels, acts);
    }

    void hide(App a) {
        Set<String> h = hiddenSet();
        h.add(a.pkg);
        Set<String> un = new HashSet<>(prefs.getStringSet("unhidden", Collections.<String>emptySet()));
        un.remove(a.pkg);
        prefs.edit().putStringSet("hidden", h).putStringSet("unhidden", un).apply();
        int idx = shown.indexOf(a);
        shown.remove(a);
        saveOrder();
        titleApp = null;
        buildGrid();
        if (shown.isEmpty()) restoreFocus();
        else focusIndex(Math.min(idx, shown.size() - 1));
    }

    void unhide(App a) {
        Set<String> h = hiddenSet();
        h.remove(a.pkg);
        Set<String> un = new HashSet<>(prefs.getStringSet("unhidden", Collections.<String>emptySet()));
        un.add(a.pkg);
        prefs.edit().putStringSet("hidden", h).putStringSet("unhidden", un).apply();
        focusPkg = a.pkg;
        applyOrder();
        saveOrder();
        titleApp = null;
        buildGrid();
        restoreFocus();
    }

    // ------------------------------------------------------------------ move mode

    void startMove(int idx) {
        if (idx < 0) return;
        movingIndex = idx;
        focusIndex(idx);
        startWiggle();
        title.setText("Move with arrows  ·  OK to place");
        title.animate().cancel();
        title.setAlpha(1f);
    }

    void endMove() {
        if (movingIndex < 0) return;
        movingIndex = -1;
        stopWiggle();
        saveOrder();
        if (titleApp != null) title.setText(titleApp.label);
        title.setAlpha(currentRow > 0 ? 0f : 1f);
    }

    void startWiggle() {
        stopWiggle();
        if (movingIndex < 0 || movingIndex >= tiles.size()) return;
        View t = tiles.get(movingIndex);
        wiggle = ObjectAnimator.ofFloat(t, "rotation", -1.8f, 1.8f);
        wiggle.setDuration(140);
        wiggle.setRepeatMode(ValueAnimator.REVERSE);
        wiggle.setRepeatCount(ValueAnimator.INFINITE);
        wiggle.start();
    }

    void stopWiggle() {
        if (wiggle != null) {
            Object t = wiggle.getTarget();
            wiggle.cancel();
            if (t instanceof View) ((View) t).setRotation(0f);
            wiggle = null;
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        resetIdle();
        int code = e.getKeyCode();
        boolean overlayUp = overlay.getVisibility() == View.VISIBLE;

        if (movingIndex >= 0 && !overlayUp) {
            boolean handled = code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
                    || code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN
                    || code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                    || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BACK
                    || code == KeyEvent.KEYCODE_ESCAPE;
            if (!handled) return super.dispatchKeyEvent(e);
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                int to = movingIndex;
                switch (code) {
                    case KeyEvent.KEYCODE_DPAD_LEFT: to--; break;
                    case KeyEvent.KEYCODE_DPAD_RIGHT: to++; break;
                    case KeyEvent.KEYCODE_DPAD_UP: to -= COLS; break;
                    case KeyEvent.KEYCODE_DPAD_DOWN: to += COLS; break;
                    default:
                        if (e.getRepeatCount() == 0) endMove();
                        return true;
                }
                if (to < 0 || to >= shown.size() || to == movingIndex) return true;
                App m = shown.remove(movingIndex);
                shown.add(to, m);
                movingIndex = to;
                focusPkg = m.pkg;
                buildGrid();
                focusIndex(to);
                startWiggle();
            }
            return true;
        }

        // Explicit links between the dock and the header buttons (focus search can't find them).
        if (!overlayUp && e.getAction() == KeyEvent.ACTION_DOWN) {
            View f = getCurrentFocus();
            if (code == KeyEvent.KEYCODE_DPAD_UP && f != null && focusedIndex >= 0 && focusedIndex < COLS
                    && focusedIndex < tiles.size() && tiles.get(focusedIndex) == f) {
                (focusedIndex <= 1 ? pillInputs : focusedIndex == 2 ? pillNet : pillSettings).requestFocus();
                return true;
            }
            if (code == KeyEvent.KEYCODE_DPAD_DOWN && (f == pillInputs || f == pillNet || f == pillSettings)) {
                focusIndex(Math.min(lastTile, COLS - 1));
                return true;
            }
        }

        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) {
            if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) {
                if (overlayUp) hideOverlay(true);
                else if (focusedIndex != 0) focusIndex(0);
            }
            return true; // Back never leaves the home screen
        }
        return super.dispatchKeyEvent(e);
    }

    // ------------------------------------------------------------------ menu overlay

    void openMenu(String heading, Bitmap art, List<String> labels, final List<Runnable> acts) {
        menuCard.removeAllViews();
        if (art != null) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(art);
            iv.setOutlineProvider(round(dp(14)));
            iv.setClipToOutline(true);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(208), dp(117));
            ilp.gravity = Gravity.CENTER_HORIZONTAL;
            ilp.bottomMargin = dp(16);
            menuCard.addView(iv, ilp);
        }
        TextView t = text(heading, 22, Color.WHITE, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.bottomMargin = dp(12);
        menuCard.addView(t, tlp);

        View first = null;
        for (int i = 0; i < labels.size(); i++) {
            final Runnable r = acts.get(i);
            TextView btn = menuPill(labels.get(i));
            btn.setOnClickListener(v -> {
                hideOverlay(true);
                if (r != null) r.run();
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(50));
            blp.topMargin = dp(9);
            menuCard.addView(btn, blp);
            if (first == null) first = btn;
        }

        band.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        gridBox.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        pillInputs.setFocusable(false);
        pillNet.setFocusable(false);
        pillSettings.setFocusable(false);
        overlay.setVisibility(View.VISIBLE);
        overlay.setAlpha(0f);
        overlay.animate().alpha(1f).setDuration(160).start();
        menuCard.setScaleX(0.94f);
        menuCard.setScaleY(0.94f);
        menuCard.animate().scaleX(1f).scaleY(1f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
        if (first != null) first.requestFocus();
    }

    void hideOverlay(boolean refocus) {
        overlay.setVisibility(View.GONE);
        band.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        gridBox.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        pillInputs.setFocusable(true);
        pillNet.setFocusable(true);
        pillSettings.setFocusable(true);
        if (refocus) {
            if (focusedIndex < 0) pillSettings.requestFocus();
            else focusIndex(focusedIndex);
        }
    }

    TextView menuPill(String s) {
        TextView t = text(s, 18, Color.WHITE, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setPadding(dp(22), 0, dp(22), 0);
        t.setFocusable(true);
        t.setClickable(true);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, rounded(dp(25), 0xFFFFFFFF));
        sl.addState(new int[]{}, rounded(dp(25), 0x17FFFFFF));
        t.setBackground(sl);
        t.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{0xFF111114, 0xFFFFFFFF}));
        t.setOnFocusChangeListener((v, has) -> v.animate().scaleX(has ? 1.03f : 1f).scaleY(has ? 1.03f : 1f)
                .setDuration(140).start());
        return t;
    }

    // ------------------------------------------------------------------ image helpers

    static Bitmap makeArt(Drawable banner, Drawable icon) {
        final int W = 480, H = 270;
        Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        if (banner != null) {
            final int SW = 48, SH = 27;
            Bitmap small = Bitmap.createBitmap(SW, SH, Bitmap.Config.ARGB_8888);
            banner.setBounds(0, 0, SW, SH);
            banner.draw(new Canvas(small));
            int[] px = new int[SW * SH];
            small.getPixels(px, 0, SW, 0, 0, SW, SH);
            int opaque = 0, counted = 0, edgeN = 0, edgeOpaque = 0;
            double lum = 0, er = 0, eg = 0, eb = 0;
            for (int y = 0; y < SH; y++) {
                for (int x = 0; x < SW; x++) {
                    int p = px[y * SW + x];
                    int al = Color.alpha(p);
                    if (al > 200) opaque++;
                    if (al > 100) {
                        lum += (0.299 * Color.red(p) + 0.587 * Color.green(p) + 0.114 * Color.blue(p)) / 255.0;
                        counted++;
                    }
                    if (x < 2 || x >= SW - 2 || y < 2 || y >= SH - 2) {
                        edgeN++;
                        if (al > 200) {
                            edgeOpaque++;
                            er += Color.red(p);
                            eg += Color.green(p);
                            eb += Color.blue(p);
                        }
                    }
                }
            }
            int backing;
            if (edgeOpaque > edgeN * 0.6) {
                backing = Color.rgb((int) (er / edgeOpaque), (int) (eg / edgeOpaque), (int) (eb / edgeOpaque));
            } else {
                double avg = counted > 0 ? lum / counted : 0.5;
                backing = avg < 0.45 ? 0xFFF2F2F5 : 0xFF1E1E26;
            }
            int bw = banner.getIntrinsicWidth(), bh = banner.getIntrinsicHeight();
            boolean fit = false;
            if (bw <= 0 || bh <= 0) {
                banner.setBounds(0, 0, W, H);
            } else {
                float ar = bw / (float) bh;
                fit = Math.abs(ar - 16f / 9f) > 0.12f;
                float s = fit ? Math.min(W / (float) bw, H / (float) bh) * 0.92f
                        : Math.max(W / (float) bw, H / (float) bh);
                int dw = Math.round(bw * s), dh = Math.round(bh * s);
                int l = (W - dw) / 2, t = (H - dh) / 2;
                banner.setBounds(l, t, l + dw, t + dh);
            }
            if (fit || opaque < px.length * 0.95) c.drawColor(backing);
            banner.draw(c);
        } else {
            int col = 0xFF3A3A48;
            if (icon != null) {
                Bitmap ib = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
                Canvas ic = new Canvas(ib);
                icon.setBounds(0, 0, 48, 48);
                icon.draw(ic);
                col = dominant(ib);
            }
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new LinearGradient(0, 0, W, H, shade(col, 0.9f, 0.95f), shade(col, 0.9f, 0.45f),
                    Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, H, p);
            if (icon != null) {
                int is = (int) (H * 0.56f);
                int l = (W - is) / 2, t = (H - is) / 2;
                icon.setBounds(l, t, l + is, t + is);
                icon.draw(c);
            }
        }
        return bm;
    }

    static int dominant(Bitmap src) {
        Bitmap s = Bitmap.createScaledBitmap(src, 24, 14, true);
        int[] px = new int[24 * 14];
        s.getPixels(px, 0, 24, 0, 0, 24, 14);
        double r = 0, g = 0, b = 0, w = 0;
        float[] hsv = new float[3];
        for (int p : px) {
            if (Color.alpha(p) < 128) continue;
            Color.colorToHSV(p, hsv);
            double wt = 0.08 + hsv[1] * hsv[2] * hsv[2];
            r += Color.red(p) * wt;
            g += Color.green(p) * wt;
            b += Color.blue(p) * wt;
            w += wt;
        }
        if (w <= 0) return 0xFF3A3A48;
        int col = Color.rgb((int) (r / w), (int) (g / w), (int) (b / w));
        Color.colorToHSV(col, hsv);
        hsv[1] = Math.min(hsv[1] * 1.15f, 0.85f);
        hsv[2] = Math.max(0.35f, Math.min(hsv[2], 0.78f));
        return Color.HSVToColor(hsv);
    }

    static int shade(int col, float satMul, float valMul) {
        float[] hsv = new float[3];
        Color.colorToHSV(col, hsv);
        hsv[1] = Math.min(1f, hsv[1] * satMul);
        hsv[2] = Math.min(1f, hsv[2] * valMul);
        return Color.HSVToColor(hsv);
    }

    // ------------------------------------------------------------------ small helpers

    int dp(float v) {
        return Math.round(v * dens);
    }

    static FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    TextView text(String s, float sp, int color, Typeface tf) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        return t;
    }

    static GradientDrawable rounded(float r, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(r);
        g.setColor(color);
        return g;
    }

    static ViewOutlineProvider round(final float r) {
        return new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r);
            }
        };
    }
}
