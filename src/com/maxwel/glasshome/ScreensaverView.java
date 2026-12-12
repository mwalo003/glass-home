package com.maxwel.glasshome;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Ambient screensaver: a photo slideshow (your "Screensaver" folder, or free online landscape
 * photos), with a large thin clock, the date and a rotating quote on top. Without photos it falls
 * back to drifting colour glows. The text block moves every minute so nothing burns in.
 */
public class ScreensaverView extends FrameLayout {
    static final int[] PALETTE = {
            0xFF7A1E2C, 0xFF1E4A7A, 0xFF5A2A7A, 0xFF1E6A5A, 0xFF7A4A1E, 0xFF2A3A7A, 0xFF6A1E5A
    };
    static final long PHOTO_MS = 20_000;
    static final String FOLDER = "screensaver";

    final Handler ui = new Handler(Looper.getMainLooper());
    final Random rnd = new Random();
    final float dens;
    final GradientDrawable glowA, glowB;
    final View glowViewA, glowViewB, scrim;
    final ImageView[] photos = new ImageView[2];
    final LinearLayout block;
    final TextView clock, ampm, date, quote, author;
    int colorA, colorB, quoteIndex = -1, front = 0, photoPos = 0;
    ValueAnimator drift;
    boolean running, photoMode;
    ExecutorService io;
    List<Uri> local = new ArrayList<>();
    Bitmap shown, pending;

    final Runnable tick = new Runnable() {
        @Override public void run() { updateClock(); ui.postDelayed(this, 5_000); }
    };
    final Runnable quoteTick = new Runnable() {
        @Override public void run() { nextQuote(true); ui.postDelayed(this, 40_000); }
    };
    final Runnable moveTick = new Runnable() {
        @Override public void run() {
            moveBlock();
            if (!photoMode) recolor();
            ui.postDelayed(this, 60_000);
        }
    };
    final Runnable photoTick = new Runnable() {
        @Override public void run() { loadNextPhoto(); }
    };

    public ScreensaverView(Context c) {
        super(c);
        dens = getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.BLACK);

        colorA = PALETTE[rnd.nextInt(PALETTE.length)];
        colorB = PALETTE[rnd.nextInt(PALETTE.length)];
        glowA = glow(colorA);
        glowB = glow(colorB);
        glowViewA = new View(c);
        glowViewA.setBackground(glowA);
        glowViewB = new View(c);
        glowViewB.setBackground(glowB);
        addView(glowViewA, new LayoutParams(-1, -1));
        addView(glowViewB, new LayoutParams(-1, -1));

        for (int i = 0; i < 2; i++) {
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setAlpha(0f);
            photos[i] = iv;
            addView(iv, new LayoutParams(-1, -1));
        }

        // Darkens the photo where the text sits, so the clock stays readable on bright pictures.
        scrim = new View(c);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.BL_TR,
                new int[]{0xD9000000, 0x66000000, 0x14000000}));
        scrim.setAlpha(0f);
        addView(scrim, new LayoutParams(-1, -1));

        block = new LinearLayout(c);
        block.setOrientation(LinearLayout.VERTICAL);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.BOTTOM);
        clock = text(c, 120, Color.WHITE, Typeface.create("sans-serif-thin", Typeface.NORMAL));
        clock.setIncludeFontPadding(false);
        row.addView(clock);
        ampm = text(c, 26, 0xFFD0D0D6, Typeface.create("sans-serif-light", Typeface.NORMAL));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
        alp.leftMargin = dp(14);
        alp.bottomMargin = dp(22);
        row.addView(ampm, alp);
        block.addView(row);

        date = text(c, 18, 0xFFD4D4DA, Typeface.create("sans-serif", Typeface.NORMAL));
        date.setLetterSpacing(0.2f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
        dlp.topMargin = dp(4);
        dlp.leftMargin = dp(6);
        block.addView(date, dlp);

        View bar = new View(c);
        bar.setBackgroundColor(0x66FFFFFF);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(36), Math.max(1, dp(2)));
        blp.topMargin = dp(40);
        blp.leftMargin = dp(6);
        blp.bottomMargin = dp(18);
        block.addView(bar, blp);

        quote = text(c, 24, 0xF2FFFFFF, Typeface.create("serif", Typeface.ITALIC));
        quote.setLineSpacing(dp(4), 1f);
        quote.setMaxLines(3);
        quote.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(-1, -2);
        qlp.leftMargin = dp(6);
        block.addView(quote, qlp);
        author = text(c, 12, 0xFFB0B0B8, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        author.setLetterSpacing(0.22f);
        LinearLayout.LayoutParams aulp = new LinearLayout.LayoutParams(-2, -2);
        aulp.topMargin = dp(12);
        aulp.leftMargin = dp(6);
        block.addView(author, aulp);

        for (TextView t : new TextView[]{clock, ampm, date, quote, author}) {
            t.setShadowLayer(dp(10), 0, dp(1), 0x99000000);
        }

        int w = Math.max(getResources().getDisplayMetrics().widthPixels,
                getResources().getDisplayMetrics().heightPixels);
        addView(block, new LayoutParams((int) (w * 0.55f), -2));
        block.setAlpha(0f);
    }

    public void start() {
        if (running) return;
        running = true;
        io = Executors.newSingleThreadExecutor();
        updateClock();
        nextQuote(false);
        post(() -> {
            placeBlock();
            block.animate().alpha(1f).setDuration(1500).start();
        });
        startDrift();
        ui.postDelayed(tick, 5_000);
        ui.postDelayed(quoteTick, 40_000);
        ui.postDelayed(moveTick, 60_000);
        io.execute(() -> {
            List<Uri> found = findLocalPhotos();
            Collections.shuffle(found, rnd);
            ui.post(() -> {
                local = found;
                loadNextPhoto();
            });
        });
    }

    public void stop() {
        running = false;
        ui.removeCallbacksAndMessages(null);
        if (drift != null) drift.cancel();
        if (io != null) io.shutdownNow();
    }

    // ------------------------------------------------------------------ photos

    /** Pictures in any folder named "Screensaver", on the TV's storage or a USB drive. */
    List<Uri> findLocalPhotos() {
        List<Uri> out = new ArrayList<>();
        Uri base = MediaStore.Images.Media.getContentUri("external");
        String[] cols = {MediaStore.Images.Media._ID, MediaStore.Images.Media.BUCKET_DISPLAY_NAME};
        try (Cursor cur = getContext().getContentResolver().query(base, cols,
                "LOWER(" + MediaStore.Images.Media.BUCKET_DISPLAY_NAME + ") = ?",
                new String[]{FOLDER}, null)) {
            if (cur != null) {
                while (cur.moveToNext()) out.add(ContentUris.withAppendedId(base, cur.getLong(0)));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    void loadNextPhoto() {
        if (!running || io == null || io.isShutdown()) return;
        final List<Uri> list = local;
        final int pos = photoPos++;
        io.execute(() -> {
            Bitmap bm = null;
            if (!list.isEmpty()) {
                bm = decodeLocal(list.get(pos % list.size()));
            }
            if (bm == null) bm = downloadOnline();
            final Bitmap result = bm;
            ui.post(() -> {
                if (!running) return;
                if (result != null) showPhoto(result);
                ui.postDelayed(photoTick, result != null ? PHOTO_MS : 60_000);
            });
        });
    }

    Bitmap decodeLocal(Uri u) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = getContext().getContentResolver().openInputStream(u)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            int s = 1;
            while (o.outWidth / (s * 2) >= 1920 || o.outHeight / (s * 2) >= 1080) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            try (InputStream in = getContext().getContentResolver().openInputStream(u)) {
                return BitmapFactory.decodeStream(in, null, o2);
            }
        } catch (Throwable t) {
            return null;
        }
    }

    /** A random high-resolution landscape photo from picsum.photos (free Unsplash-licensed images). */
    Bitmap downloadOnline() {
        HttpURLConnection con = null;
        try {
            URL url = new URL("https://picsum.photos/1920/1080?random=" + rnd.nextInt(1_000_000));
            con = (HttpURLConnection) url.openConnection();
            con.setConnectTimeout(8000);
            con.setReadTimeout(15000);
            con.setInstanceFollowRedirects(true);
            try (InputStream in = con.getInputStream()) {
                return BitmapFactory.decodeStream(in);
            }
        } catch (Throwable t) {
            return null;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    void showPhoto(Bitmap bm) {
        final ImageView next = photos[1 - front];
        final ImageView prev = photos[front];
        next.setImageBitmap(bm);
        next.setAlpha(0f);
        next.bringToFront();
        scrim.bringToFront();
        block.bringToFront();
        // Slow "Ken Burns" zoom and drift.
        float s0 = 1.0f, s1 = 1.10f;
        next.setScaleX(s0);
        next.setScaleY(s0);
        next.setTranslationX(0);
        next.setTranslationY(0);
        next.animate().alpha(1f).setDuration(2000).start();
        next.animate().scaleX(s1).scaleY(s1)
                .translationX((rnd.nextFloat() - 0.5f) * dp(60))
                .translationY((rnd.nextFloat() - 0.5f) * dp(40))
                .setDuration(PHOTO_MS + 4000).setInterpolator(new LinearInterpolator()).start();
        prev.animate().alpha(0f).setDuration(2000).start();
        front = 1 - front;
        if (!photoMode) {
            photoMode = true;
            scrim.animate().alpha(1f).setDuration(2000).start();
            glowViewA.animate().alpha(0f).setDuration(2000).start();
            glowViewB.animate().alpha(0f).setDuration(2000).start();
            moveBlock();
        }
        shown = bm;
    }

    // ------------------------------------------------------------------ text

    void updateClock() {
        Date now = new Date();
        boolean h24 = DateFormat.is24HourFormat(getContext());
        clock.setText(DateFormat.format(h24 ? "HH:mm" : "h:mm", now));
        ampm.setVisibility(h24 ? GONE : VISIBLE);
        ampm.setText(DateFormat.format("a", now).toString().toUpperCase(Locale.getDefault()));
        date.setText(DateFormat.format("EEEE  d MMMM", now).toString().toUpperCase(Locale.getDefault()));
    }

    void nextQuote(boolean animate) {
        String[][] qs = MainActivity.QUOTES;
        int next = rnd.nextInt(qs.length);
        if (qs.length > 1 && next == quoteIndex) next = (next + 1) % qs.length;
        quoteIndex = next;
        final String[] q = qs[next];
        if (!animate) {
            quote.setText("“" + q[0] + "”");
            author.setText(q[1].toUpperCase(Locale.getDefault()));
            return;
        }
        quote.animate().alpha(0f).setDuration(600).withEndAction(() -> {
            quote.setText("“" + q[0] + "”");
            author.setText(q[1].toUpperCase(Locale.getDefault()));
            quote.animate().alpha(1f).setDuration(900).start();
            author.setAlpha(0f);
            author.animate().alpha(1f).setDuration(900).start();
        }).start();
        author.animate().alpha(0f).setDuration(600).start();
    }

    void moveBlock() {
        block.animate().alpha(0f).setDuration(1200).withEndAction(() -> {
            placeBlock();
            block.animate().alpha(1f).setDuration(1500).start();
        }).start();
    }

    void placeBlock() {
        int W = getWidth(), H = getHeight();
        int bw = block.getWidth(), bh = block.getHeight();
        if (W == 0 || bw == 0) return;
        int m = dp(64);
        float x, y;
        if (photoMode) {
            // Stay in the darkened lower-left area, shifting a little each time.
            x = m + rnd.nextFloat() * dp(80);
            y = H - bh - m - rnd.nextFloat() * dp(60);
        } else {
            x = m + rnd.nextFloat() * Math.max(0, W - bw - 2 * m);
            y = m + rnd.nextFloat() * Math.max(0, H - bh - 2 * m);
        }
        block.setTranslationX(x);
        block.setTranslationY(Math.max(m, y));
    }

    // ------------------------------------------------------------------ glow fallback

    void recolor() {
        final int fromA = colorA, fromB = colorB;
        final int toA = PALETTE[rnd.nextInt(PALETTE.length)];
        final int toB = PALETTE[rnd.nextInt(PALETTE.length)];
        final ArgbEvaluator ev = new ArgbEvaluator();
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(8000);
        a.addUpdateListener(an -> {
            float f = (float) an.getAnimatedValue();
            colorA = (int) ev.evaluate(f, fromA, toA);
            colorB = (int) ev.evaluate(f, fromB, toB);
            glowA.setColors(colors(colorA));
            glowB.setColors(colors(colorB));
        });
        a.start();
    }

    void startDrift() {
        drift = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        drift.setDuration(90_000);
        drift.setRepeatCount(ValueAnimator.INFINITE);
        drift.setInterpolator(null);
        drift.addUpdateListener(an -> {
            if (photoMode) return;
            float t = (float) an.getAnimatedValue();
            glowA.setGradientCenter(0.30f + 0.18f * (float) Math.cos(t), 0.40f + 0.20f * (float) Math.sin(t));
            glowB.setGradientCenter(0.72f + 0.16f * (float) Math.cos(t * 2 + 1.3f), 0.62f + 0.18f * (float) Math.sin(t + 2.1f));
            glowViewA.invalidate();
            glowViewB.invalidate();
        });
        drift.start();
    }

    GradientDrawable glow(int c) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        int w = Math.max(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels);
        g.setGradientRadius(w * 0.55f);
        g.setColors(colors(c));
        return g;
    }

    static int[] colors(int c) {
        return new int[]{(c & 0x00FFFFFF) | 0x8C000000, (c & 0x00FFFFFF) | 0x26000000, 0x00000000};
    }

    TextView text(Context c, float sp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        return t;
    }

    int dp(float v) { return Math.round(v * dens); }
}
