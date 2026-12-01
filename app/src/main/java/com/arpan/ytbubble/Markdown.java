package com.arpan.ytbubble;

/** Converts the basic Markdown Claude uses (headings, bold, italics, lists, code) into simple HTML for a TextView. */
public final class Markdown {

    private Markdown() {}

    public static String toHtml(String md) {
        StringBuilder sb = new StringBuilder();
        for (String raw : md.replace("\r", "").split("\n", -1)) {
            String line = escape(raw);
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                sb.append("<br>");
            } else if (trimmed.matches("^-{3,}$|^\\*{3,}$|^_{3,}$")) {
                sb.append("<br>――――――――――<br>");
            } else if (trimmed.startsWith("#### ")) {
                sb.append("<b>").append(inline(trimmed.substring(5))).append("</b><br>");
            } else if (trimmed.startsWith("### ")) {
                sb.append("<h5>").append(inline(trimmed.substring(4))).append("</h5>");
            } else if (trimmed.startsWith("## ")) {
                sb.append("<h4>").append(inline(trimmed.substring(3))).append("</h4>");
            } else if (trimmed.startsWith("# ")) {
                sb.append("<h3>").append(inline(trimmed.substring(2))).append("</h3>");
            } else if (trimmed.matches("^[-*•] .*")) {
                int indent = raw.length() - raw.replaceAll("^\\s+", "").length();
                sb.append(indent >= 2 ? "&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;◦ " : "&nbsp;&nbsp;• ")
                  .append(inline(trimmed.substring(2))).append("<br>");
            } else if (trimmed.startsWith("&gt; ")) {
                sb.append("<i>").append(inline(trimmed.substring(5))).append("</i><br>");
            } else if (trimmed.startsWith("|")) {
                sb.append("<tt>").append(inline(trimmed)).append("</tt><br>");
            } else {
                sb.append(inline(line)).append("<br>");
            }
        }
        return sb.toString();
    }

    private static String inline(String s) {
        s = s.replaceAll("\\*\\*(.+?)\\*\\*", "<b>$1</b>");
        s = s.replaceAll("__(.+?)__", "<b>$1</b>");
        s = s.replaceAll("(?<![*\\w])\\*(?!\\s)(.+?)(?<!\\s)\\*(?![*\\w])", "<i>$1</i>");
        s = s.replaceAll("`([^`]+)`", "<tt>$1</tt>");
        return s;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
