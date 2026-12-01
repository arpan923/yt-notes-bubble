package com.arpan.ytbubble;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Plain-Java helpers (no Android classes) so they can be unit-tested anywhere. */
public final class CaptionParser {

    private CaptionParser() {}

    public static final class Segment {
        public final double start; // seconds
        public final String text;

        public Segment(double start, String text) {
            this.start = start;
            this.text = text;
        }
    }

    // ---------------------------------------------------------------- video id

    private static final Pattern VIDEO_ID = Pattern.compile(
            "(?:youtube\\.com/(?:watch\\?(?:[^\\s#]*?&)?v=|shorts/|live/|embed/|v/)|youtu\\.be/)([A-Za-z0-9_-]{11})");

    /** Returns the 11-character video id found in any YouTube link inside the text, or null. */
    public static String extractVideoId(String text) {
        if (text == null) return null;
        Matcher m = VIDEO_ID.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    /** YouTube's share subject looks like: Watch "Some title" on YouTube */
    public static String titleFromShareSubject(String subject) {
        if (subject == null) return null;
        int a = subject.indexOf('"');
        int b = subject.lastIndexOf('"');
        if (a >= 0 && b > a) return subject.substring(a + 1, b);
        return null;
    }

    // ---------------------------------------------------------------- caption XML

    private static final Pattern TEXT_TAG = Pattern.compile(
            "<text\\b([^>]*)>(.*?)</text>", Pattern.DOTALL);
    private static final Pattern P_TAG = Pattern.compile(
            "<p\\b([^>]*)>(.*?)</p>", Pattern.DOTALL);
    private static final Pattern ATTR_START = Pattern.compile("\\bstart=\"([0-9.]+)\"");
    private static final Pattern ATTR_T = Pattern.compile("\\bt=\"([0-9]+)\"");

    /** Parses YouTube timed-text XML (both the classic and the "srv3" format). */
    public static List<Segment> parseCaptionXml(String xml) {
        List<Segment> out = new ArrayList<>();
        if (xml == null || xml.isEmpty()) return out;

        Matcher m = TEXT_TAG.matcher(xml);
        while (m.find()) {
            Matcher s = ATTR_START.matcher(m.group(1));
            double start = s.find() ? parseDouble(s.group(1)) : 0;
            add(out, start, m.group(2));
        }
        if (!out.isEmpty()) return out;

        m = P_TAG.matcher(xml);
        while (m.find()) {
            Matcher t = ATTR_T.matcher(m.group(1));
            double start = t.find() ? parseDouble(t.group(1)) / 1000.0 : 0;
            add(out, start, m.group(2));
        }
        return out;
    }

    private static void add(List<Segment> out, double start, String raw) {
        String text = cleanText(raw);
        if (!text.isEmpty()) out.add(new Segment(start, text));
    }

    /** Removes tags, decodes entities (twice, YouTube often double-escapes) and tidies spaces. */
    public static String cleanText(String raw) {
        String t = raw.replaceAll("<[^>]+>", "");
        t = unescape(unescape(t));
        t = t.replace('\n', ' ').replace('\u00A0', ' ');
        return t.replaceAll("\\s+", " ").trim();
    }

    private static final Pattern ENTITY = Pattern.compile("&(#[0-9]+|#[xX][0-9a-fA-F]+|[a-zA-Z]+);");

    public static String unescape(String s) {
        if (s.indexOf('&') < 0) return s;
        Matcher m = ENTITY.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String e = m.group(1);
            String rep;
            try {
                if (e.startsWith("#x") || e.startsWith("#X")) {
                    rep = new String(Character.toChars(Integer.parseInt(e.substring(2), 16)));
                } else if (e.startsWith("#")) {
                    rep = new String(Character.toChars(Integer.parseInt(e.substring(1))));
                } else {
                    switch (e) {
                        case "amp": rep = "&"; break;
                        case "lt": rep = "<"; break;
                        case "gt": rep = ">"; break;
                        case "quot": rep = "\""; break;
                        case "apos": rep = "'"; break;
                        case "nbsp": rep = " "; break;
                        default: rep = m.group(0);
                    }
                }
            } catch (RuntimeException ex) {
                rep = m.group(0);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static double parseDouble(String s) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---------------------------------------------------------------- transcript text

    /**
     * Joins caption segments into readable paragraphs of about 30 seconds each.
     * With timestamps: "[02:30] text ...".
     */
    public static String buildTranscript(List<Segment> segs, boolean timestamps) {
        StringBuilder out = new StringBuilder();
        StringBuilder para = new StringBuilder();
        double blockStart = -1;
        for (Segment s : segs) {
            if (blockStart < 0) blockStart = s.start;
            if (s.start - blockStart >= 30 && para.length() > 0) {
                flush(out, para, blockStart, timestamps);
                blockStart = s.start;
            }
            if (para.length() > 0) para.append(' ');
            para.append(s.text);
        }
        if (para.length() > 0) flush(out, para, blockStart, timestamps);
        return out.toString().trim();
    }

    private static void flush(StringBuilder out, StringBuilder para, double start, boolean ts) {
        if (ts) out.append('[').append(formatTime(start)).append("] ");
        out.append(para).append("\n\n");
        para.setLength(0);
    }

    public static String formatTime(double seconds) {
        int t = (int) Math.floor(seconds);
        int h = t / 3600, m = (t % 3600) / 60, s = t % 60;
        return h > 0
                ? String.format(Locale.US, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.US, "%02d:%02d", m, s);
    }

    public static int wordCount(String text) {
        String t = text.trim();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    // ---------------------------------------------------------------- JSON in HTML

    /** Finds "marker" in the page and returns the balanced {...} JSON object that follows it. */
    public static String extractJsonObjectAfter(String html, String marker) {
        if (html == null) return null;
        int i = html.indexOf(marker);
        if (i < 0) return null;
        int start = html.indexOf('{', i + marker.length());
        if (start < 0) return null;
        int depth = 0;
        boolean inStr = false, esc = false;
        for (int k = start; k < html.length(); k++) {
            char c = html.charAt(k);
            if (inStr) {
                if (esc) esc = false;
                else if (c == '\\') esc = true;
                else if (c == '"') inStr = false;
            } else if (c == '"') {
                inStr = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) return html.substring(start, k + 1);
            }
        }
        return null;
    }

    private static final Pattern API_KEY = Pattern.compile("\"INNERTUBE_API_KEY\"\\s*:\\s*\"([A-Za-z0-9_-]+)\"");

    public static String extractApiKey(String html) {
        if (html == null) return null;
        Matcher m = API_KEY.matcher(html);
        return m.find() ? m.group(1) : null;
    }

    // ---------------------------------------------------------------- track choice

    /**
     * Lower rank = better. Manual captions in a preferred language first, then auto-generated
     * captions in a preferred language, then any manual track, then anything else.
     */
    public static int rankTrack(String lang, boolean auto, List<String> preferred) {
        int idx = -1;
        String l = lang == null ? "" : lang.toLowerCase(Locale.US);
        for (int i = 0; i < preferred.size(); i++) {
            String p = preferred.get(i).trim().toLowerCase(Locale.US);
            if (!p.isEmpty() && (l.equals(p) || l.startsWith(p + "-"))) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) return (auto ? 50 : 0) + idx;
        return auto ? 300 : 200;
    }
}
