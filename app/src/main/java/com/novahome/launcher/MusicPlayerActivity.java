package com.novahome.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.Random;

/** Premium NEXORA Music 4.6.7 — compact player, custom playlist sheet, smooth open. */
public final class MusicPlayerActivity extends Activity {
    private static final int BG = 0xFF050508;
    private static final int SURFACE = 0xFF12101A;
    private static final int SURFACE_2 = 0xFF1A1726;
    private static final int PINK = 0xFFFF5CB8;
    private static final int VIOLET = 0xFF9B75FF;
    private static final int MUTED = 0xFF9B94B0;
    private static final int AUDIO_PERMISSION = 7301;
    private static final int NOTIFICATION_PERMISSION = 7302;

    private final ArrayList<Track> library = new ArrayList<>();
    private final ArrayList<Track> queue = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean receiverRegistered = false;
    private final BroadcastReceiver transportReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String action = intent.getStringExtra("action");
            if (MusicPlaybackService.ACTION_NEXT.equals(action)) nextTrack();
            else if (MusicPlaybackService.ACTION_PREVIOUS.equals(action)) playAt(Math.max(0, current - 1));
            else if ("completed".equals(action)) {
                if (repeat) playAt(current); else nextTrack();
            }
        }
    };
    private int current = -1;
    private boolean shuffle = false, repeat = false, dragging = false;
    private LinearLayout root, trackList;
    private TextView title, artist, playButton, timeLabel, durationLabel, countLabel;
    private TextView shuffleBtn, repeatBtn;
    private SeekBar seek;
    private EditText search;
    private Nexora3DVisualizer visualizer;
    private SharedPreferences saved;
    private final Runnable ticker = new Runnable() {
        @Override public void run() { updateProgress(); handler.postDelayed(this, 500); }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        saved = getSharedPreferences("nexora_music", MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildScreen();
        playEntrance();
        IntentFilter transport = new IntentFilter("com.novahome.launcher.music.TRANSPORT");
        if (Build.VERSION.SDK_INT >= 33)
            registerReceiver(transportReceiver, transport, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(transportReceiver, transport);
        receiverRegistered = true;
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && hasAudioPermission())
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION);
        if (hasAudioPermission()) scanLibrary(); else requestAudioPermission();
        try { overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); } catch (Exception ignored) {}
    }

    @Override public void finish() {
        super.finish();
        try { overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); } catch (Exception ignored) {}
    }

    private boolean hasAudioPermission() {
        if (Build.VERSION.SDK_INT >= 33)
            return checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED;
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestAudioPermission() {
        if (Build.VERSION.SDK_INT < 23) return;
        ArrayList<String> missing = new ArrayList<>();
        String audio = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (checkSelfPermission(audio) != PackageManager.PERMISSION_GRANTED) missing.add(audio);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            missing.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!missing.isEmpty()) requestPermissions(missing.toArray(new String[0]), AUDIO_PERMISSION);
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == AUDIO_PERMISSION) {
            if (hasAudioPermission()) scanLibrary();
            else showEmpty("Allow music access to browse songs on your phone.");
        }
    }

    private void buildScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(14), dp(8), dp(14), dp(18));
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);

        // One page-level scroller keeps the player, controls, search and library
        // reachable on short displays instead of trapping scrolling in the song list.
        ScrollView pageScroll = new ScrollView(this);
        pageScroll.setFillViewport(true);
        pageScroll.setClipToPadding(false);
        pageScroll.setVerticalScrollBarEnabled(false);
        pageScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        pageScroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        pageScroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        setContentView(pageScroll);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = pill("‹  Home", false);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(-2, dp(38)));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        TextView brand = text("NEXORA  ·  MUSIC", 11, PINK, true);
        brand.setLetterSpacing(0.10f);
        top.addView(brand);
        root.addView(top, margin(-1, -2, 0, 12));

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView headingTitle = text("Your soundtrack", 25, Color.WHITE, true);
        heading.addView(headingTitle, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView tag = pill("NEXORA MUSIC", true);
        heading.addView(tag, new LinearLayout.LayoutParams(-2, dp(32)));
        root.addView(heading);
        TextView subtitle = text("A calmer space for everything you love to hear.", 12, MUTED, false);
        root.addView(subtitle, margin(-1, -2, 0, 8));

        LinearLayout stage = new LinearLayout(this);
        stage.setOrientation(LinearLayout.VERTICAL);
        stage.setGravity(Gravity.CENTER);
        stage.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable stageBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF30204A, 0xFF191526, 0xFF10101B});
        stageBg.setCornerRadius(dp(22));
        stageBg.setStroke(dp(1), 0x554E3C73);
        stage.setBackground(stageBg);
        stage.setElevation(dp(3));
        visualizer = new Nexora3DVisualizer(this);
        int availableHeightDp = Math.round(getResources().getDisplayMetrics().heightPixels / getResources().getDisplayMetrics().density);
        // Keep the visualizer deliberately compact; the entire page now scrolls.
        int visualizerHeight = availableHeightDp < 680 ? 64 : (availableHeightDp < 760 ? 78 : 96);
        stage.addView(visualizer, new LinearLayout.LayoutParams(-1, dp(visualizerHeight)));
        TextView live = text("✦   LIVE VISUALIZER", 10, 0xFFD8B7FF, true);
        live.setGravity(Gravity.CENTER);
        stage.addView(live);
        root.addView(stage, margin(-1, dp(visualizerHeight + 28), 0, 8));

        title = text("Choose a song", 20, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        root.addView(title, margin(-1, -2, 0, 2));
        artist = text("Your local music library", 12, MUTED, false);
        artist.setGravity(Gravity.CENTER);
        root.addView(artist, margin(-1, -2, 0, 10));

        seek = new SeekBar(this);
        seek.setMax(1000);
        if (Build.VERSION.SDK_INT >= 21) {
            seek.setProgressTintList(android.content.res.ColorStateList.valueOf(PINK));
            seek.setThumbTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
            seek.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF2A2538));
        }
        root.addView(seek, margin(-1, dp(22), 0, 0));
        LinearLayout times = new LinearLayout(this);
        times.setGravity(Gravity.CENTER_VERTICAL);
        timeLabel = text("0:00", 11, MUTED, false);
        durationLabel = text("0:00", 11, MUTED, false);
        times.addView(timeLabel, new LinearLayout.LayoutParams(0, -2, 1));
        times.addView(durationLabel);
        root.addView(times, margin(-1, -2, 0, 4));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean user) {
                if (user && MusicPlaybackService.duration() > 0)
                    timeLabel.setText(format(MusicPlaybackService.duration() * p / 1000));
            }
            public void onStartTrackingTouch(SeekBar b) { dragging = true; }
            public void onStopTrackingTouch(SeekBar b) {
                dragging = false;
                if (MusicPlaybackService.duration() > 0)
                    MusicPlaybackService.seekTo(MusicPlaybackService.duration() * b.getProgress() / 1000);
            }
        });

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(0, dp(3), 0, dp(6));
        shuffleBtn = control("⇄", false);
        TextView previous = control("⏮", false);
        playButton = control("▶", true);
        TextView next = control("⏭", false);
        repeatBtn = control("↻", false);
        controls.addView(shuffleBtn);
        controls.addView(previous);
        controls.addView(playButton);
        controls.addView(next);
        controls.addView(repeatBtn);
        root.addView(controls);

        shuffleBtn.setOnClickListener(v -> { shuffle = !shuffle; shuffleBtn.setTextColor(shuffle ? PINK : Color.WHITE); press(shuffleBtn); });
        repeatBtn.setOnClickListener(v -> { repeat = !repeat; repeatBtn.setTextColor(repeat ? PINK : Color.WHITE); press(repeatBtn); });
        previous.setOnClickListener(v -> { press(previous); playAt(Math.max(0, current - 1)); });
        next.setOnClickListener(v -> { press(next); nextTrack(); });
        playButton.setOnClickListener(v -> { press(playButton); togglePlayback(); });

        LinearLayout libraryHeader = new LinearLayout(this);
        libraryHeader.setGravity(Gravity.CENTER_VERTICAL);
        libraryHeader.setPadding(0, dp(4), 0, dp(6));
        TextView libraryTitle = text("YOUR LIBRARY", 12, PINK, true);
        libraryTitle.setLetterSpacing(0.12f);
        libraryHeader.addView(libraryTitle, new LinearLayout.LayoutParams(0, -2, 1));
        countLabel = text("0", 11, MUTED, true);
        libraryHeader.addView(countLabel);
        TextView playlists = pill("Playlists", true);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, dp(32));
        plp.leftMargin = dp(10);
        libraryHeader.addView(playlists, plp);
        playlists.setOnClickListener(v -> showPlaylists());
        root.addView(libraryHeader);

        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0xFF6E6782);
        search.setHint("⌕   Search your music");
        search.setTextSize(14);
        search.setPadding(dp(14), 0, dp(14), 0);
        search.setBackground(surface(18, true));
        root.addView(search, margin(-1, dp(46), 0, 9));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int before, int count) { renderTracks(s.toString()); }
            public void afterTextChanged(Editable e) {}
        });

        trackList = new LinearLayout(this);
        trackList.setOrientation(LinearLayout.VERTICAL);
        trackList.setClipToPadding(false);
        // The page ScrollView owns vertical movement, so every section can be
        // reached even when the keyboard or a compact viewport reduces height.
        root.addView(trackList, new LinearLayout.LayoutParams(-1, -2));
    }

    private void playEntrance() {
        if (root == null) return;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(16));
            child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(36L * i).setDuration(300L)
                    .setInterpolator(new DecelerateInterpolator(1.4f)).start();
        }
    }

    private void scanLibrary() {
        library.clear();
        String[] cols = { MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM };
        try (Cursor c = getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cols,
                MediaStore.Audio.Media.IS_MUSIC + "!=0", null, MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC")) {
            if (c != null) while (c.moveToNext()) {
                long id = c.getLong(0);
                Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
                library.add(new Track(uri, value(c, 1, "Unknown track"), value(c, 2, "Unknown artist"), value(c, 3, "")));
            }
        } catch (Exception e) {
            showEmpty("Couldn't scan music: " + e.getMessage());
            return;
        }
        countLabel.setText(library.size() + " tracks");
        renderTracks("");
        String active = MusicPlaybackService.currentUri();
        if (active != null) {
            for (int i = 0; i < library.size(); i++) {
                if (library.get(i).uri.toString().equals(active)) {
                    current = i;
                    title.setText(MusicPlaybackService.currentTitle());
                    artist.setText(MusicPlaybackService.currentArtist());
                    break;
                }
            }
        }
        if (library.isEmpty()) showEmpty("No music found. Add audio files to your phone, then scan again.");
    }

    private String value(Cursor c, int index, String fallback) {
        String v = c.getString(index);
        return v == null || v.trim().isEmpty() ? fallback : v;
    }

    private void showEmpty(String message) {
        trackList.removeAllViews();
        TextView t = text(message, 13, MUTED, false);
        t.setPadding(dp(12), dp(20), dp(12), dp(12));
        trackList.addView(t);
        TextView rescan = pill("Scan again", true);
        trackList.addView(rescan, margin(-1, dp(40), 0, 8));
        rescan.setOnClickListener(v -> {
            if (hasAudioPermission()) scanLibrary(); else requestAudioPermission();
        });
    }

    private void renderTracks(String query) {
        if (trackList == null) return;
        trackList.removeAllViews();
        String q = query.toLowerCase(Locale.ROOT);
        int shown = 0;
        for (int i = 0; i < library.size(); i++) {
            Track t = library.get(i);
            if (!q.isEmpty() && !t.title.toLowerCase(Locale.ROOT).contains(q) && !t.artist.toLowerCase(Locale.ROOT).contains(q)) continue;
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(8), dp(10), dp(8));
            row.setBackground(surface(14, false));
            row.setOrientation(LinearLayout.HORIZONTAL);
            TextView art = text("♫", 16, shown % 2 == 0 ? PINK : VIOLET, true);
            art.setGravity(Gravity.CENTER);
            GradientDrawable artBg = new GradientDrawable();
            artBg.setColors(new int[]{0xFF2A1F3D, 0xFF1A1428});
            artBg.setOrientation(GradientDrawable.Orientation.TL_BR);
            artBg.setCornerRadius(dp(10));
            art.setBackground(artBg);
            row.addView(art, new LinearLayout.LayoutParams(dp(42), dp(42)));
            LinearLayout meta = new LinearLayout(this);
            meta.setOrientation(LinearLayout.VERTICAL);
            meta.setPadding(dp(12), 0, dp(6), 0);
            TextView tt = text(t.title, 13, Color.WHITE, true);
            tt.setMaxLines(1); tt.setEllipsize(android.text.TextUtils.TruncateAt.END);
            meta.addView(tt);
            TextView aa = text(t.artist, 11, MUTED, false);
            aa.setMaxLines(1); aa.setEllipsize(android.text.TextUtils.TruncateAt.END);
            meta.addView(aa);
            row.addView(meta, new LinearLayout.LayoutParams(0, -2, 1));
            boolean isFav = saved.getStringSet("favourites", Collections.<String>emptySet()).contains(t.uri.toString());
            TextView fav = text(isFav ? "♥" : "♡", 18, PINK, true);
            row.addView(fav);
            fav.setOnClickListener(v -> toggleFavourite(t, fav));
            row.setOnClickListener(v -> playAt(index));
            row.setOnLongClickListener(v -> { showTrackActions(t); return true; });
            pressable(row);
            trackList.addView(row, margin(-1, -2, 0, 6));
            shown++;
        }
        if (shown == 0)
            trackList.addView(text(library.isEmpty() ? "Scan your phone to find music." : "No matching songs.", 12, MUTED, false), margin(-1, -2, 8, 8));
    }

    private java.util.Set<String> playlistNames() {
        return new java.util.HashSet<>(saved.getStringSet("playlist_names", Collections.<String>emptySet()));
    }
    private void savePlaylistNames(java.util.Set<String> names) {
        saved.edit().putStringSet("playlist_names", names).apply();
    }

    private void showPlaylists() {
        ArrayList<String> names = new ArrayList<>(playlistNames());
        Collections.sort(names);
        final android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(18), dp(16), dp(18), dp(18));
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(0xFF14121C);
        sheetBg.setCornerRadius(dp(22));
        sheetBg.setStroke(dp(1), 0x55A070FF);
        sheet.setBackground(sheetBg);
        TextView head = text("YOUR PLAYLISTS", 13, VIOLET, true);
        head.setLetterSpacing(0.12f);
        sheet.addView(head, margin(-1, -2, 0, 12));
        TextView create = rowAction("＋  Create playlist", true);
        sheet.addView(create, margin(-1, dp(48), 0, 8));
        create.setOnClickListener(v -> { dialog.dismiss(); createPlaylist(); });
        ScrollView sc = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sc.addView(list);
        int h = Math.min(dp(280), dp(48) + names.size() * dp(52));
        sheet.addView(sc, new LinearLayout.LayoutParams(-1, Math.max(dp(40), h)));
        if (names.isEmpty()) {
            TextView empty = text("No playlists yet. Create one to organize your songs.", 12, MUTED, false);
            empty.setPadding(dp(4), dp(8), dp(4), dp(8));
            list.addView(empty);
        } else {
            for (String n : names) {
                TextView row = rowAction(n, false);
                list.addView(row, margin(-1, dp(46), 0, 6));
                final String playlistName = n;
                row.setOnClickListener(v -> { dialog.dismiss(); managePlaylist(playlistName); });
            }
        }
        TextView close = text("CLOSE", 12, PINK, true);
        close.setGravity(Gravity.END);
        close.setPadding(0, dp(12), dp(4), 0);
        close.setOnClickListener(v -> dialog.dismiss());
        sheet.addView(close);
        dialog.setContentView(sheet);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x99000000));
            dialog.getWindow().setLayout(-1, -2);
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
        dialog.show();
        sheet.setAlpha(0f); sheet.setScaleX(0.94f); sheet.setScaleY(0.94f);
        sheet.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    private TextView rowAction(String label, boolean accent) {
        TextView t = text(label, 14, accent ? 0xFF0A0612 : Color.WHITE, true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(16), 0, dp(16), 0);
        GradientDrawable bg = new GradientDrawable();
        if (accent) {
            bg.setColors(new int[]{PINK, VIOLET});
            bg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        } else {
            bg.setColor(0xFF1C1828);
            bg.setStroke(dp(1), 0x334E3D70);
        }
        bg.setCornerRadius(dp(14));
        t.setBackground(bg);
        return t;
    }

    private void createPlaylist() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Playlist name");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(MUTED);
        input.setBackgroundColor(0xFF1C1828);
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        new android.app.AlertDialog.Builder(this).setTitle("New playlist").setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) { toast("Enter a playlist name."); return; }
                    java.util.Set<String> names = playlistNames();
                    if (names.contains(name)) { toast("That playlist already exists."); return; }
                    names.add(name); savePlaylistNames(names);
                    saved.edit().putStringSet("playlist_" + name, new java.util.HashSet<String>()).apply();
                    toast("Playlist created.");
                }).show();
    }

    private void managePlaylist(String name) {
        new android.app.AlertDialog.Builder(this).setTitle(name)
                .setItems(new String[]{"Play playlist", "Rename", "Delete"}, (d, w) -> {
                    if (w == 0) {
                        java.util.Set<String> ids = saved.getStringSet("playlist_" + name, Collections.<String>emptySet());
                        queue.clear(); int first = -1;
                        for (int i = 0; i < library.size(); i++)
                            if (ids.contains(library.get(i).uri.toString())) {
                                if (first < 0) first = i; else queue.add(library.get(i));
                            }
                        if (first >= 0) playAt(first); else toast("No available tracks in this playlist.");
                    } else if (w == 1) {
                        EditText input = new EditText(this); input.setText(name);
                        new android.app.AlertDialog.Builder(this).setTitle("Rename playlist").setView(input)
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Save", (x, y) -> {
                                    String next = input.getText().toString().trim();
                                    if (next.isEmpty() || next.equals(name)) return;
                                    java.util.Set<String> names = playlistNames();
                                    names.remove(name); names.add(next); savePlaylistNames(names);
                                    saved.edit().putStringSet("playlist_" + next,
                                            new java.util.HashSet<>(saved.getStringSet("playlist_" + name, Collections.<String>emptySet())))
                                            .remove("playlist_" + name).apply();
                                    toast("Playlist renamed.");
                                }).show();
                    } else {
                        java.util.Set<String> names = playlistNames();
                        names.remove(name); savePlaylistNames(names);
                        saved.edit().remove("playlist_" + name).apply();
                        toast("Playlist deleted.");
                    }
                }).show();
    }

    private void showTrackActions(Track track) {
        new android.app.AlertDialog.Builder(this).setTitle(track.title)
                .setItems(new String[]{"Add to queue", "Add to playlist"}, (d, w) -> {
                    if (w == 0) { queue.add(track); toast("Added to queue (" + queue.size() + ")."); }
                    else {
                        ArrayList<String> names = new ArrayList<>(playlistNames());
                        if (names.isEmpty()) { createPlaylist(); return; }
                        String[] labels = names.toArray(new String[0]);
                        new android.app.AlertDialog.Builder(this).setTitle("Add to playlist")
                                .setItems(labels, (x, y) -> {
                                    java.util.Set<String> ids = new java.util.HashSet<>(
                                            saved.getStringSet("playlist_" + labels[y], Collections.<String>emptySet()));
                                    ids.add(track.uri.toString());
                                    saved.edit().putStringSet("playlist_" + labels[y], ids).apply();
                                    toast("Added to " + labels[y]);
                                }).show();
                    }
                }).show();
    }

    private void toggleFavourite(Track t, TextView view) {
        java.util.Set<String> fav = new java.util.HashSet<>(saved.getStringSet("favourites", Collections.<String>emptySet()));
        if (!fav.add(t.uri.toString())) fav.remove(t.uri.toString());
        saved.edit().putStringSet("favourites", fav).apply();
        view.setText(fav.contains(t.uri.toString()) ? "♥" : "♡");
    }

    private void playAt(int index) {
        if (index < 0 || index >= library.size()) return;
        current = index; Track t = library.get(index);
        Intent i = new Intent(this, MusicPlaybackService.class).setAction(MusicPlaybackService.ACTION_PLAY);
        i.putExtra(MusicPlaybackService.EXTRA_URI, t.uri.toString());
        i.putExtra(MusicPlaybackService.EXTRA_TITLE, t.title);
        i.putExtra(MusicPlaybackService.EXTRA_ARTIST, t.artist);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            title.setText(t.title);
            artist.setText(t.artist + (t.album.isEmpty() ? "" : "  ·  " + t.album));
            playButton.setText("⏸"); durationLabel.setText("…"); seek.setProgress(0);
            visualizer.setPlaying(true); handler.removeCallbacks(ticker); handler.post(ticker);
        } catch (Exception e) { toast("Playback couldn't start: " + e.getMessage()); }
    }

    private void nextTrack() {
        if (!queue.isEmpty()) {
            Track queued = queue.remove(0);
            for (int i = 0; i < library.size(); i++)
                if (library.get(i).uri.equals(queued.uri)) { playAt(i); return; }
        }
        if (library.isEmpty()) return;
        int n;
        if (shuffle) {
            n = new Random().nextInt(library.size());
            if (library.size() > 1 && n == current) n = (n + 1) % library.size();
        } else n = (current + 1) % library.size();
        playAt(n);
    }

    private void togglePlayback() {
        if (current < 0) { if (!library.isEmpty()) playAt(0); return; }
        MusicPlaybackService.command(this, MusicPlaybackService.ACTION_TOGGLE);
        handler.postDelayed(() -> {
            boolean playing = MusicPlaybackService.isPlaying();
            playButton.setText(playing ? "⏸" : "▶");
            visualizer.setPlaying(playing);
        }, 180);
    }

    private void updateProgress() {
        int d = MusicPlaybackService.duration(), p = MusicPlaybackService.position();
        if (d > 0) {
            if (!dragging) { seek.setProgress(p * 1000 / d); timeLabel.setText(format(p)); }
            durationLabel.setText(format(d));
        }
        boolean playing = MusicPlaybackService.isPlaying();
        if (current >= 0) { playButton.setText(playing ? "⏸" : "▶"); visualizer.setPlaying(playing); }
    }

    private String format(int ms) {
        int sec = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%d:%02d", sec / 60, sec % 60);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private TextView control(String s, boolean primary) {
        TextView t = text(s, primary ? 22 : 16, primary ? 0xFF0A0612 : Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        if (primary) {
            bg.setColors(new int[]{PINK, VIOLET});
            bg.setOrientation(GradientDrawable.Orientation.TL_BR);
            bg.setCornerRadius(dp(28));
        } else {
            bg.setColor(SURFACE_2);
            bg.setCornerRadius(dp(22));
            bg.setStroke(dp(1), 0x334E3D70);
        }
        t.setBackground(bg);
        int size = primary ? dp(56) : dp(44);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
        p.setMargins(dp(6), 0, dp(6), 0);
        t.setLayoutParams(p);
        return t;
    }

    private TextView pill(String s, boolean accent) {
        TextView t = text(s, 12, accent ? 0xFF0A0612 : Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable bg = new GradientDrawable();
        if (accent) {
            bg.setColors(new int[]{PINK, VIOLET});
            bg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        } else {
            bg.setColor(SURFACE_2);
            bg.setStroke(dp(1), 0x445B4A8A);
        }
        bg.setCornerRadius(dp(16));
        t.setBackground(bg);
        return t;
    }

    private GradientDrawable surface(int radius, boolean elevated) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(elevated ? SURFACE_2 : SURFACE);
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), elevated ? 0x445B4A8A : 0x33352E48);
        return d;
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout.LayoutParams margin(int w, int h, int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(top); p.bottomMargin = dp(bottom);
        return p;
    }

    private void press(View v) {
        v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();
    }

    private void pressable(View v) {
        v.setOnTouchListener((view, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN)
                view.animate().scaleX(0.98f).scaleY(0.98f).alpha(0.9f).setDuration(90).start();
            else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL)
                view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140)
                        .setInterpolator(new DecelerateInterpolator()).start();
            return false;
        });
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(ticker);
        if (receiverRegistered) {
            try { unregisterReceiver(transportReceiver); } catch (Exception ignored) {}
            receiverRegistered = false;
        }
        if (visualizer != null) visualizer.setPlaying(false);
        super.onDestroy();
    }

    static final class Track {
        final Uri uri; final String title, artist, album;
        Track(Uri uri, String title, String artist, String album) {
            this.uri = uri; this.title = title; this.artist = artist;
            this.album = album == null ? "" : album;
        }
    }
}
