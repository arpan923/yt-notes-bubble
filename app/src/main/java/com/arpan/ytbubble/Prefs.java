package com.arpan.ytbubble;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Small settings store. */
public final class Prefs {

    private Prefs() {}

    public static final String DEFAULT_PROMPT =
            "You are an expert teacher. Convert the YouTube video transcript below into well-structured lecture notes.\n"
            + "\n"
            + "Format:\n"
            + "1. Title and a 2-3 line overview of the lecture\n"
            + "2. Sections with clear headings, in the same order as the lecture\n"
            + "3. Key terms and definitions in bold\n"
            + "4. Formulas, steps and worked examples written out clearly\n"
            + "5. Important points / exam tips\n"
            + "6. A short summary, then 5 quick revision questions with answers\n"
            + "\n"
            + "Rules: use simple language; fix obvious transcription mistakes; don't add facts that aren't in "
            + "the transcript unless you mark them as \"Note:\". Write the notes in English even if the "
            + "transcript is in another language.";

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static String prompt(Context c) {
        String p = sp(c).getString("prompt", null);
        return (p == null || p.trim().isEmpty()) ? DEFAULT_PROMPT : p;
    }

    public static void setPrompt(Context c, String p) {
        sp(c).edit().putString("prompt", p).apply();
    }

    public static boolean timestamps(Context c) {
        return sp(c).getBoolean("timestamps", true);
    }

    public static void setTimestamps(Context c, boolean v) {
        sp(c).edit().putBoolean("timestamps", v).apply();
    }

    public static String langsRaw(Context c) {
        return sp(c).getString("langs", "en,hi,bn");
    }

    public static void setLangs(Context c, String v) {
        sp(c).edit().putString("langs", v).apply();
    }

    public static List<String> langs(Context c) {
        List<String> out = new ArrayList<>();
        for (String s : langsRaw(c).split("[,\\s]+")) {
            if (!s.trim().isEmpty()) out.add(s.trim());
        }
        return out;
    }

    public static int bubbleX(Context c, int def) { return sp(c).getInt("bx", def); }
    public static int bubbleY(Context c, int def) { return sp(c).getInt("by", def); }

    public static void setBubblePos(Context c, int x, int y) {
        sp(c).edit().putInt("bx", x).putInt("by", y).apply();
    }
}
