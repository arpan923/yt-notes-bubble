package com.arpan.ytbubble;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.List;

/** Setup screen: permissions, start/stop the bubble, settings, saved notes. */
public class MainActivity extends Activity {

    private LinearLayout col;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView sv = new ScrollView(this);
        col = Ui.column(this, 18);
        sv.addView(col);
        setContentView(sv);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    private void build() {
        col.removeAllViews();

        Ui.add(col, Ui.title(this, "YT Notes Bubble"), 0);
        Ui.add(col, Ui.muted(this,
                "Turn any YouTube lecture into notes with Claude — uses your normal Claude app, no API, no extra cost."), 4);

        // ---- Step 1: overlay permission
        boolean overlay = Settings.canDrawOverlays(this);
        Ui.add(col, Ui.heading(this, "1. Allow the bubble"), 0);
        if (overlay) {
            Ui.add(col, Ui.body(this, "✓ \"Display over other apps\" is allowed."), 0);
        } else {
            Ui.add(col, Ui.body(this,
                    "Android needs permission to show the bubble on top of YouTube. "
                    + "Tap below, find YT Notes Bubble and switch it on."), 0);
            Ui.add(col, Ui.primary(this, "Allow display over other apps", v -> startActivity(new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))), 8);
        }

        // ---- Step 2: start / stop
        Ui.add(col, Ui.heading(this, "2. Bubble"), 0);
        boolean running = BubbleService.running;
        Button toggle = running
                ? Ui.secondary(this, "Stop bubble", v -> {
                    stopService(new Intent(this, BubbleService.class));
                    col.postDelayed(this::build, 300);
                })
                : Ui.primary(this, "Start bubble", v -> {
                    if (!Settings.canDrawOverlays(this)) {
                        Toast.makeText(this, "Do step 1 first", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    startForegroundService(new Intent(this, BubbleService.class));
                    Toast.makeText(this, "Bubble started — open YouTube", Toast.LENGTH_SHORT).show();
                    col.postDelayed(this::build, 300);
                });
        toggle.setEnabled(overlay || running);
        Ui.add(col, toggle, 0);

        // ---- How to use
        Ui.add(col, Ui.heading(this, "How to use"), 0);
        Ui.add(col, Ui.body(this,
                "1. In YouTube, open a video → Share → Copy link.\n"
                + "2. Tap the bubble → \"Yes, fetch\".\n"
                + "3. Tap \"Send to Claude\" → in Claude, tap Send.\n"
                + "4. To keep the notes here: long-press Claude's reply → Share → YT Notes Bubble.\n\n"
                + "Shortcut: in YouTube, Share → YT Notes Bubble also works.\n"
                + "Drag the bubble to move it · drag it onto the ✕ at the bottom to close it."), 0);

        // ---- Saved notes
        Ui.add(col, Ui.heading(this, "Saved notes"), 0);
        List<File> notes = NotesStore.list(this);
        if (notes.isEmpty()) {
            Ui.add(col, Ui.muted(this, "No notes yet."), 0);
        } else {
            for (File f : notes) {
                String title;
                try {
                    title = NotesStore.titleOf(NotesStore.read(f));
                } catch (Exception e) {
                    title = f.getName();
                }
                TextView item = Ui.body(this, "📄 " + title + "\n");
                item.append(NotesStore.dateOf(f));
                item.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
                item.setOnClickListener(v -> startActivity(new Intent(this, NotesActivity.class)
                        .putExtra(NotesActivity.EXTRA_FILE, f.getAbsolutePath())));
                Ui.add(col, item, 0);
            }
        }

        // ---- Settings
        Ui.add(col, Ui.heading(this, "Settings"), 0);
        Ui.add(col, Ui.muted(this, "Instructions sent to Claude with every transcript:"), 0);
        EditText prompt = new EditText(this);
        prompt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        prompt.setMinLines(4);
        prompt.setMaxLines(12);
        prompt.setTextSize(13);
        prompt.setText(Prefs.prompt(this));
        Ui.add(col, prompt, 4);

        Ui.add(col, Ui.muted(this, "Preferred caption languages, in order (codes, e.g. en, hi, bn):"), 10);
        EditText langs = new EditText(this);
        langs.setSingleLine(true);
        langs.setText(Prefs.langsRaw(this));
        Ui.add(col, langs, 4);

        CheckBox ts = new CheckBox(this);
        ts.setText("Include timestamps in the transcript");
        ts.setChecked(Prefs.timestamps(this));
        Ui.add(col, ts, 8);

        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        l1.setMargins(0, 0, Ui.dp(this, 6), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        l2.setMargins(Ui.dp(this, 6), 0, 0, 0);
        row.addView(Ui.secondary(this, "Reset", v -> {
            Prefs.setPrompt(this, Prefs.DEFAULT_PROMPT);
            Prefs.setLangs(this, "en,hi,bn");
            Prefs.setTimestamps(this, true);
            build();
            Toast.makeText(this, "Settings reset", Toast.LENGTH_SHORT).show();
        }), l1);
        row.addView(Ui.primary(this, "Save settings", v -> {
            Prefs.setPrompt(this, prompt.getText().toString());
            Prefs.setLangs(this, langs.getText().toString());
            Prefs.setTimestamps(this, ts.isChecked());
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
        }), l2);
        Ui.add(col, row, 10);

        Ui.add(col, Ui.muted(this, "\nCaptions are downloaded straight from YouTube on your phone. "
                + "Videos without captions can't be transcribed."), 12);
    }
}
