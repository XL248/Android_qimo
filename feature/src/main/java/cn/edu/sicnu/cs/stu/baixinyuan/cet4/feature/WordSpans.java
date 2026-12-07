package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.View;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 点词查义：把英文正文按词切开，每个词挂一个可点击区间。
 *
 * <p>不用 HTML 也不用 WebView——纯 Spannable，滚动和选中都不受影响。
 */
public final class WordSpans {

    /** 允许词内出现的符号：连字符与撇号，例如 well-being / don't。 */
    private static final Pattern WORD = Pattern.compile("[A-Za-z]+(?:['\\u2019-][A-Za-z]+)*");

    private WordSpans() {
    }

    public static void bind(TextView target, String text, Consumer<String> onWordClick) {
        if (target == null) {
            return;
        }
        if (text == null || text.isEmpty()) {
            target.setText("");
            return;
        }
        if (onWordClick == null) {
            target.setText(text);
            return;
        }
        SpannableString ss = new SpannableString(text);
        Matcher m = WORD.matcher(text);
        List<int[]> ranges = new ArrayList<>();
        while (m.find()) {
            ranges.add(new int[]{m.start(), m.end()});
        }
        for (final int[] r : ranges) {
            final String word = text.substring(r[0], r[1]);
            ClickableSpan span = new ClickableSpan() {
                @Override
                public void onClick(View widget) {
                    onWordClick.accept(word);
                }

                @Override
                public void updateDrawState(TextPaint ds) {
                    // 不画下划线，保持阅读观感；颜色用正文色，靠点击反馈
                    ds.setUnderlineText(false);
                }
            };
            ss.setSpan(span, r[0], r[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        target.setText(ss);
        target.setMovementMethod(LinkMovementMethod.getInstance());
        target.setHighlightColor(0x332E7D32);
    }
}
