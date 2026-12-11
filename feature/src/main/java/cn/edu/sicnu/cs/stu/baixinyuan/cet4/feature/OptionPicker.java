package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.graphics.Color;
import android.view.View;
import android.widget.TextView;

/**
 * 四个选项的选中/判分着色。四个 TextView 由页面自己 inflate，这里只管状态。
 *
 * <p>选中态只改颜色，不改布局——避免点击时列表跳动。
 * 底色用 selector（f_opt_normal），按下有反馈；判分后换成实心色块并锁住点击。
 */
public final class OptionPicker {

    public static final String[] LABELS = {"A", "B", "C", "D"};

    private static final int COLOR_TEXT = Color.parseColor("#1F2933");

    private final TextView[] views = new TextView[4];
    private String selected;
    private Runnable onChange;
    private boolean enabled = true;

    private OptionPicker(TextView a, TextView b, TextView c, TextView d) {
        views[0] = a;
        views[1] = b;
        views[2] = c;
        views[3] = d;
        for (int i = 0; i < views.length; i++) {
            final int index = i;
            if (views[i] == null) {
                continue;
            }
            views[i].setTag(LABELS[i]);
            views[i].setOnClickListener(v -> {
                if (!enabled) {
                    return;
                }
                select(LABELS[index]);
            });
        }
    }

    public static OptionPicker attach(TextView a, TextView b, TextView c, TextView d) {
        return new OptionPicker(a, b, c, d);
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    public String selected() {
        return selected;
    }

    public void select(String letter) {
        if (letter == null) {
            selected = null;
        } else {
            selected = letter.trim().toUpperCase();
        }
        paint();
        if (onChange != null) {
            onChange.run();
        }
    }

    public void setEnabledState(boolean enabled) {
        this.enabled = enabled;
        for (TextView v : views) {
            if (v != null) {
                // setEnabled(false) 会让 View 不再接收触摸，光改 clickable 不够
                v.setEnabled(enabled);
                v.setClickable(enabled);
            }
        }
    }

    /** 用选项文本填充四个 TextView，形如「A. xxx」。 */
    public void bindOptions(String a, String b, String c, String d) {
        String[] texts = {a, b, c, d};
        for (int i = 0; i < views.length; i++) {
            if (views[i] == null) {
                continue;
            }
            String body = texts[i] == null ? "" : texts[i];
            views[i].setText(LABELS[i] + ". " + body);
        }
        reset();
    }

    public void reset() {
        selected = null;
        enabled = true;
        for (TextView v : views) {
            if (v != null) {
                // reveal() 会把选项置为 disabled，复用同一组 View 时必须还原
                v.setEnabled(true);
                v.setClickable(true);
                v.setVisibility(View.VISIBLE);
                v.setBackgroundResource(R.drawable.f_opt_normal);
                v.setTextColor(COLOR_TEXT);
                v.setSelected(false);
            }
        }
    }

    /** 判分后标色：正确答案绿、选错的红、其余恢复常态。 */
    public void reveal(String chosen, String correct) {
        String picked = chosen == null ? null : chosen.trim().toUpperCase();
        String right = correct == null ? null : correct.trim().toUpperCase();
        for (int i = 0; i < views.length; i++) {
            TextView v = views[i];
            if (v == null) {
                continue;
            }
            String label = LABELS[i];
            v.setEnabled(false);
            if (label.equals(right)) {
                v.setBackgroundResource(R.drawable.f_bg_option_right);
                v.setTextColor(Color.WHITE);
            } else if (label.equals(picked)) {
                v.setBackgroundResource(R.drawable.f_bg_option_wrong);
                v.setTextColor(Color.WHITE);
            } else {
                v.setBackgroundResource(R.drawable.f_bg_option);
                v.setTextColor(COLOR_TEXT);
            }
        }
    }

    private void paint() {
        for (int i = 0; i < views.length; i++) {
            TextView v = views[i];
            if (v == null) {
                continue;
            }
            boolean on = LABELS[i].equals(selected);
            v.setSelected(on);
            if (on) {
                v.setBackgroundResource(R.drawable.f_bg_option_selected);
                v.setTextColor(Color.WHITE);
            } else {
                v.setBackgroundResource(R.drawable.f_opt_normal);
                v.setTextColor(COLOR_TEXT);
            }
        }
    }

    /** 供外部需要时拿到底层 View（例如禁用点击）。 */
    public TextView at(int index) {
        return index >= 0 && index < views.length ? views[index] : null;
    }
}
