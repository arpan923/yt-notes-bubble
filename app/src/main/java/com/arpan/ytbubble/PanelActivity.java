package com.arpan.ytbubble;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * The small floating window:
 *  - opened by tapping the bubble (reads the copied YouTube link), or
 *  - opened from the Share menu (a YouTube link -> fetch; Claude's notes -> save them).
 */
public class PanelActivity extends Activity {

    public static final String ACTION_FROM_BUBBLE = "com.arpan.ytbubble.FROM_BUBBLE";
    public static final String CLAUDE_PACKAGE = "com.anthropic.claude";

    /** Above this size the transcript is sent as a .txt attachment instead of plain text. */
    private static final int MAX_INLINE_CHARS = 90_000;

    private LinearLayout box;
    private boolean waitingForClipboard;
    private int generation; // ignores results from a fetch the user has moved away from

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView sv = new ScrollView(this);
        box = Ui.column(this, 20);
        sv.addView(box);
        setContentView(sv);
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent);
    }

    private void handle(Intent intent) {
        generation++;
        String action = intent != null ? intent.getAction() : null;

        if (Intent.ACTION_SEND.equals(action)) {
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            String subject = intent.getStringExtra(Intent.EXTRA_SUBJECT);
            if (text == null || text.trim().isEmpty()) {
                showNoLink("Nothing was shared.");
                return;
            }
            String id = CaptionParser.extractVideoId(text);
            if (id != null && text.length() < 600) {
                showConfirm(id, CaptionParser.titleFromShareSubject(subject));
            } else {
                saveIncomingNotes(text);
            }
            return;
        }

        // Opened from the bubble: Android only lets an app read the clipboard once its window has focus.
        waitingForClipboard = true;
        reset();
        Ui.add(box, Ui.muted(this, "Looking for a copied YouTube link…"), 0);
        if (hasWindowFocus()) readClipboard();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && waitingForClipboard) readClipboard();
    }

    private void readClipboard() {
        waitingForClipboard = false;
        String text = null;
        try {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            ClipData clip = cm != null ? cm.getPrimaryClip() : null;
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence cs = clip.getItemAt(0).coerceToText(this);
                if (cs != null) text = cs.toString();
            }
        } catch (Exception ignored) { }

        String id = CaptionParser.extractVideoId(text);
        if (id != null) {
            showConfirm(id, null);
        } else {
            showNoLink(null);
        }
    }

    // ---------------------------------------------------------------- screens

    private void reset() {
        box.removeAllViews();
        TextView head = Ui.title(this, "YT Notes Bubble");
        Ui.add(box, head, 0);
    }

    private void showNoLink(String extra) {
        reset();
        if (extra != null) Ui.add(box, Ui.body(this, extra), 10);
        Ui.add(box, Ui.body(this,
                "No YouTube link found.\n\nIn YouTube tap Share → Copy link, then tap the bubble again. "
                + "Or paste the link here:"), 10);

        EditText input = new EditText(this);
        input.setHint("https://youtu.be/…");
        input.setSingleLine(true);
        Ui.add(box, input, 8);

        Ui.add(box, Ui.primary(this, "Fetch transcript", v -> {
            String id = CaptionParser.extractVideoId(input.getText().toString());
            if (id == null) {
                Toast.makeText(this, "That doesn't look like a YouTube link", Toast.LENGTH_SHORT).show();
            } else {
                showConfirm(id, null);
            }
        }), 10);
        Ui.add(box, Ui.secondary(this, "Saved notes & settings", v -> {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        }), 8);
        Ui.add(box, Ui.secondary(this, "Close", v -> finish()), 8);
    }

    private void showConfirm(String videoId, String title) {
        reset();
        Ui.add(box, Ui.body(this, "Fetch the transcript of this video?"), 10);
        TextView t = Ui.body(this, title != null ? "“" + title + "”" : "Video ID: " + videoId);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        Ui.add(box, t, 6);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        half.setMargins(0, 0, Ui.dp(this, 6), 0);
        row.addView(Ui.secondary(this, "Cancel", v -> finish()), half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        half2.setMargins(Ui.dp(this, 6), 0, 0, 0);
        row.addView(Ui.primary(this, "Yes, fetch", v -> startFetch(videoId)), half2);
        Ui.add(box, row, 16);
    }

    private void startFetch(String videoId) {
        reset();
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ProgressBar pb = new ProgressBar(this);
        row.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        TextView msg = Ui.body(this, "   Fetching transcript…");
        row.addView(msg);
        Ui.add(box, row, 14);

        final int myGen = ++generation;
        new Thread(() -> {
            TranscriptFetcher.Result result = null;
            String error = null;
            try {
                result = new TranscriptFetcher().fetch(videoId, Prefs.langs(this));
            } catch (TranscriptFetcher.FetchException e) {
                error = e.getMessage();
            } catch (Exception e) {
                error = "Something went wrong: " + e;
            }
            final TranscriptFetcher.Result r = result;
            final String err = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || myGen != generation) return;
                if (r != null) showReady(r);
                else showError(videoId, err);
            });
        }, "transcript-fetch").start();
    }

    private void showError(String videoId, String error) {
        reset();
        Ui.add(box, Ui.body(this, "Couldn't get the transcript."), 10);
        Ui.add(box, Ui.muted(this, error), 6);
        Ui.add(box, Ui.primary(this, "Try again", v -> startFetch(videoId)), 16);
        Ui.add(box, Ui.secondary(this, "Close", v -> finish()), 8);
    }

    private void showReady(TranscriptFetcher.Result r) {
        boolean ts = Prefs.timestamps(this);
        String transcript = CaptionParser.buildTranscript(r.segments, ts);
        int words = CaptionParser.wordCount(transcript);
        double lastStart = r.segments.get(r.segments.size() - 1).start;

        final String message = buildMessage(r, transcript);

        reset();
        Ui.add(box, Ui.body(this, "✓ Transcript ready"), 10);
        if (r.title != null) {
            TextView t = Ui.body(this, r.title);
            t.setTypeface(null, android.graphics.Typeface.BOLD);
            Ui.add(box, t, 6);
        }
        Ui.add(box, Ui.muted(this, String.format(Locale.US, "%,d words · about %s long · %s%s",
                words, CaptionParser.formatTime(lastStart), r.languageName,
                r.autoGenerated ? " (auto-generated)" : "")), 4);

        Ui.add(box, Ui.primary(this, "Send to Claude", v -> sendToClaude(message, r.videoId)), 16);
        Ui.add(box, Ui.secondary(this, "Copy & open Claude", v -> copyAndOpenClaude(message)), 8);
        Ui.add(box, Ui.secondary(this, "Close", v -> finish()), 8);
        Ui.add(box, Ui.muted(this,
                "In Claude, just tap Send. When the notes are ready, long-press Claude's reply → Share → "
                + "YT Notes Bubble to save them here."), 12);
    }

    private String buildMessage(TranscriptFetcher.Result r, String transcript) {
        StringBuilder sb = new StringBuilder();
        sb.append(Prefs.prompt(this)).append("\n\n");
        sb.append("Video: ").append(r.title != null ? r.title : r.videoId).append('\n');
        if (r.channel != null) sb.append("Channel: ").append(r.channel).append('\n');
        sb.append("Link: https://youtu.be/").append(r.videoId).append('\n');
        sb.append("Caption language: ").append(r.languageName)
          .append(r.autoGenerated ? " (auto-generated, may contain errors)" : "").append("\n\n");
        sb.append("TRANSCRIPT:\n\n").append(transcript);
        return sb.toString();
    }

    // ---------------------------------------------------------------- hand-off to Claude

    private void sendToClaude(String message, String videoId) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain");

        if (message.length() > MAX_INLINE_CHARS) {
            // Very long lecture: attach as a file (Android can't pass huge text between apps).
            try {
                String name = "transcript_" + videoId + ".txt";
                File f = new File(ShareFileProvider.shareDir(this), name);
                try (FileOutputStream os = new FileOutputStream(f)) {
                    os.write(message.getBytes(StandardCharsets.UTF_8));
                }
                Uri uri = ShareFileProvider.uriFor(name);
                send.putExtra(Intent.EXTRA_STREAM, uri);
                send.putExtra(Intent.EXTRA_TEXT,
                        "Please follow the instructions at the top of the attached file and turn the transcript into lecture notes.");
                send.setClipData(ClipData.newUri(getContentResolver(), name, uri));
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception e) {
                Toast.makeText(this, "Couldn't prepare the file: " + e.getMessage(), Toast.LENGTH_LONG).show();
                return;
            }
        } else {
            send.putExtra(Intent.EXTRA_TEXT, message);
        }

        Intent toClaude = new Intent(send).setPackage(CLAUDE_PACKAGE);
        try {
            startActivity(toClaude);
            finish();
            return;
        } catch (ActivityNotFoundException ignored) {
            // Claude app missing or doesn't accept this share: fall back to the normal share menu.
        } catch (RuntimeException e) {
            Toast.makeText(this, "Too large to share directly — copied instead.", Toast.LENGTH_LONG).show();
            copyAndOpenClaude(message);
            return;
        }
        try {
            startActivity(Intent.createChooser(send, "Send transcript to…"));
            finish();
        } catch (Exception e) {
            copyAndOpenClaude(message);
        }
    }

    private void copyAndOpenClaude(String message) {
        try {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText("Transcript for Claude", message));
            Toast.makeText(this, "Copied! In Claude, long-press the message box → Paste.", Toast.LENGTH_LONG).show();
        } catch (RuntimeException e) {
            Toast.makeText(this, "Transcript too large to copy. Use \"Send to Claude\".", Toast.LENGTH_LONG).show();
            return;
        }
        Intent launch = getPackageManager().getLaunchIntentForPackage(CLAUDE_PACKAGE);
        if (launch != null) {
            startActivity(launch);
            finish();
        } else {
            Toast.makeText(this, "Claude app not found — open it and paste.", Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- notes coming back

    private void saveIncomingNotes(String text) {
        try {
            File f = NotesStore.save(this, text);
            Toast.makeText(this, "Notes saved", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, NotesActivity.class)
                    .putExtra(NotesActivity.EXTRA_FILE, f.getAbsolutePath())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't save notes: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
