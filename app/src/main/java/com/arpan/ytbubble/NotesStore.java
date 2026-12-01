package com.arpan.ytbubble;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Saves notes that Claude shares back into the app (one .md file each, private to the app). */
public final class NotesStore {

    private NotesStore() {}

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "notes");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File save(Context c, String text) throws IOException {
        String name = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".md";
        File f = new File(dir(c), name);
        try (FileOutputStream os = new FileOutputStream(f)) {
            os.write(text.getBytes(StandardCharsets.UTF_8));
        }
        return f;
    }

    public static List<File> list(Context c) {
        File[] files = dir(c).listFiles((d, n) -> n.endsWith(".md"));
        List<File> out = new ArrayList<>();
        if (files == null) return out;
        Arrays.sort(files, (a, b) -> b.getName().compareTo(a.getName())); // newest first
        out.addAll(Arrays.asList(files));
        return out;
    }

    public static String read(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int off = 0;
            while (off < b.length) {
                int n = in.read(b, off, b.length - off);
                if (n < 0) break;
                off += n;
            }
            return new String(b, 0, off, StandardCharsets.UTF_8);
        }
    }

    /** First meaningful line, without markdown symbols. */
    public static String titleOf(String text) {
        for (String line : text.split("\n")) {
            String t = line.replaceAll("[#*_`>]", "").trim();
            if (!t.isEmpty()) return t.length() > 80 ? t.substring(0, 80) + "…" : t;
        }
        return "Untitled notes";
    }

    public static String dateOf(File f) {
        return new SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(new Date(f.lastModified()));
    }
}
