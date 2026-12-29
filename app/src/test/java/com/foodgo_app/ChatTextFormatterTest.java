package com.foodgo_app;

import static org.junit.Assert.assertEquals;

import android.graphics.Typeface;
import android.text.Spanned;
import android.text.style.StyleSpan;

import com.foodgo_app.util.ChatTextFormatter;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ChatTextFormatterTest {

    @Test
    public void rendersBoldAndBullets() {
        Spanned result = (Spanned) ChatTextFormatter.format("Chọn **Bún bò Huế**.\n- **Giá**: 60 000 đ\n* 15 phút");

        assertEquals("Chọn Bún bò Huế.\n• Giá: 60 000 đ\n• 15 phút", result.toString());
        StyleSpan[] spans = result.getSpans(0, result.length(), StyleSpan.class);
        assertEquals(2, spans.length);
        assertEquals(Typeface.BOLD, spans[0].getStyle());
        assertEquals("Bún bò Huế", result.subSequence(
                result.getSpanStart(spans[0]), result.getSpanEnd(spans[0])).toString());
    }

    @Test
    public void keepsPlainTextAndUnclosedMarkers() {
        assertEquals("Giá 50-60k, 2 * 3, **dở", ChatTextFormatter.format("Giá 50-60k, 2 * 3, **dở").toString());
        assertEquals("", ChatTextFormatter.format(null).toString());
    }
}
