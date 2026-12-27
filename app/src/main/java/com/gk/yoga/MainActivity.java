package com.gk.yoga;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final List<String> names = new ArrayList<>();
    private final List<Uri> uris = new ArrayList<>();
    private SharedPreferences saved;
    private VideoView video;
    private ProgressBar bar;
    private TextView points;
    private int position;

    // Counts only time actually played: 180 seconds = 1 zen point.
    private final Runnable tick = new Runnable() {
        public void run() {
            if (video != null && video.isPlaying()) {
                int seconds = saved.getInt("seconds", 0) + 1;
                saved.edit().putInt("seconds", seconds).apply();
                bar.setMax(video.getDuration());
                bar.setProgress(video.getCurrentPosition());
                points.setText("Zen points: " + seconds / 180);
            }
            timer.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        saved = getSharedPreferences("yoga", MODE_PRIVATE);
        showMenu();
        timer.post(tick);
    }

    private LinearLayout page() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setPadding(40, 40, 40, 40);
        page.setFitsSystemWindows(true);
        return page;
    }

    private void button(LinearLayout page, String text, int size, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(size);
        b.setOnClickListener(action);
        page.addView(b, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showMenu() {
        video = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        loadVideos();
        LinearLayout page = page();
        TextView score = new TextView(this);
        score.setText("Zen points: " + saved.getInt("seconds", 0) / 180);
        score.setTextSize(22);
        score.setGravity(Gravity.CENTER);
        page.addView(score);
        if (!names.isEmpty()) {
            button(page, "START", 36, v -> playRandom(""));
            for (int m : new int[] {5, 10, 15, 20, 30, 45}) {
                String tag = " - " + m + "min - ";
                for (String n : names) {
                    if (n.contains(tag)) {
                        button(page, m + " min", 20, v -> playRandom(tag));
                        break;
                    }
                }
            }
        }
        button(page, names.isEmpty() ? "Choose your video folder" : "Change folder", 16,
            v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 1));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(page);
        setContentView(scroll);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        getContentResolver().takePersistableUriPermission(data.getData(),
            Intent.FLAG_GRANT_READ_URI_PERMISSION);
        saved.edit().putString("folder", data.getData().toString()).apply();
        showMenu();
    }

    private void loadVideos() {
        names.clear();
        uris.clear();
        String folder = saved.getString("folder", null);
        if (folder == null) return;
        Uri tree = Uri.parse(folder);
        try {
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(
                tree, DocumentsContract.getTreeDocumentId(tree));
            String[] columns = {DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME};
            try (Cursor c = getContentResolver().query(children, columns, null, null, null)) {
                while (c != null && c.moveToNext()) {
                    if (c.getString(1).toLowerCase().endsWith(".mp4")) {
                        names.add(c.getString(1));
                        uris.add(DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)));
                    }
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Choose the folder again", Toast.LENGTH_LONG).show();
        }
    }

    private void playRandom(String tag) {
        List<Uri> matches = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            if (names.get(i).contains(tag)) matches.add(uris.get(i));
        }
        LinearLayout page = page();
        points = new TextView(this);
        points.setTextSize(20);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        video = new VideoView(this);
        page.addView(points);
        page.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        page.addView(video, new LinearLayout.LayoutParams(-1, 0, 1));
        MediaController controls = new MediaController(this);
        controls.setAnchorView(video);
        video.setMediaController(controls);
        video.setVideoURI(matches.get(new Random().nextInt(matches.size())));
        video.setOnCompletionListener(player -> showMenu());
        setContentView(page);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        video.start();
    }

    @Override protected void onPause() {
        super.onPause();
        if (video != null) { position = video.getCurrentPosition(); video.pause(); }
    }

    @Override protected void onResume() {
        super.onResume();
        if (video != null) video.seekTo(position);
    }

    @Override public void onBackPressed() {
        if (video != null) showMenu(); else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        timer.removeCallbacks(tick);
        super.onDestroy();
    }
}
