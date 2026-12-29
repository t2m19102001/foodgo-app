package com.foodgo_app.util;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatTextFormatter {

    private static final Pattern BULLET = Pattern.compile("(?m)^([ \\t]*)[-*][ \\t]+");
    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");

    // shortcut: chi ho tro **dam** va gach dau dong, dung Markwon neu can bang/link/tieu de
    public static CharSequence format(String text) {
        if (text == null) return "";
        String source = BULLET.matcher(text).replaceAll("$1• ");
        SpannableStringBuilder result = new SpannableStringBuilder();
        Matcher matcher = BOLD.matcher(source);
        int last = 0;
        while (matcher.find()) {
            result.append(source, last, matcher.start());
            result.append(matcher.group(1), new StyleSpan(Typeface.BOLD), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            last = matcher.end();
        }
        return result.append(source, last, source.length());
    }
}
