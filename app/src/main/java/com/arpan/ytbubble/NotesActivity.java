package com.arpan.ytbubble;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.text.Html;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/** Shows one saved set of notes, nicely formatted. */
public class NotesActivity extends Activity {

    public static final String EXTRA_FILE = "file";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String path = getIntent().getStringExtra(EXTRA_FILE);
        File file = path != null ? new File(path) : null;
        String text;
        try {
            text = NotesStore.read(file);
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't open these notes", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        final String notes = text;
        setTitle(NotesStore.titleOf(notes));

        ScrollView sv = new ScrollView(this);
        LinearLayout col = Ui.column(this, 16);
        sv.addView(col);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(Ui.secondary(this, "Copy", v -> {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText("Notes", notes));
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        }), weighted(0, 4));
        actions.addView(Ui.secondary(this, "Share", v -> {
            Intent s = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, NotesStore.titleOf(notes))
                    .putExtra(Intent.EXTRA_TEXT, notes);
            startActivity(Intent.createChooser(s, "Share notes"));
        }), weighted(4, 4));
        actions.addView(Ui.secondary(this, "Delete", v -> new AlertDialog.Builder(this)
                .setMessage("Delete these notes?")
                .setPositiveButton("Delete", (d, w) -> {
                    if (file.delete()) Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton("Cancel", null)
                .show()), weighted(4, 0));
        Ui.add(col, actions, 0);

        Ui.add(col, Ui.muted(this, "Saved " + NotesStore.dateOf(file)), 12);

        TextView body = Ui.body(this, "");
        body.setTextSize(15);
        body.setTextIsSelectable(true);
        body.setText(Html.fromHtml(Markdown.toHtml(notes), Html.FROM_HTML_MODE_LEGACY));
        Ui.add(col, body, 8);

        setContentView(sv);
    }

    private LinearLayout.LayoutParams weighted(int leftDp, int rightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(Ui.dp(this, leftDp), 0, Ui.dp(this, rightDp), 0);
        return lp;
    }
}
