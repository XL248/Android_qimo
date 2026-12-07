package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenQuestion;

/**
 * 一题一块：题干 + 四个选项 + 结果行。
 *
 * <p>整体听力和精听共用这一块，保证两处交互一致。
 */
public final class QuestionBlock {

    public final View root;
    public final OptionPicker picker;

    private final ListenQuestion question;
    private final TextView stemView;
    private final TextView resultView;

    private QuestionBlock(Context ctx, ListenQuestion question) {
        this.question = question;

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(ctx, 14);
        box.setPadding(pad, pad, pad, pad);
        box.setBackgroundResource(R.drawable.f_bg_card);

        stemView = new TextView(ctx);
        stemView.setTextColor(0xFF1F2933);
        stemView.setTextSize(15f);
        stemView.setTypeface(Typeface.DEFAULT_BOLD);
        stemView.setLineSpacing(Ui.dp(ctx, 2), 1f);
        stemView.setText(question.orderNo + ". " + question.questionEn);
        box.addView(stemView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView a = option(ctx);
        TextView b = option(ctx);
        TextView c = option(ctx);
        TextView d = option(ctx);
        box.addView(a, optionParams(ctx, false));
        box.addView(b, optionParams(ctx, true));
        box.addView(c, optionParams(ctx, true));
        box.addView(d, optionParams(ctx, true));

        picker = OptionPicker.attach(a, b, c, d);
        picker.bindOptions(question.optionA, question.optionB, question.optionC, question.optionD);

        resultView = new TextView(ctx);
        resultView.setTextSize(13f);
        resultView.setLineSpacing(Ui.dp(ctx, 3), 1f);
        resultView.setTextColor(0xFF5B6773);
        resultView.setVisibility(View.GONE);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Ui.dp(ctx, 10);
        box.addView(resultView, rp);

        this.root = box;
    }

    public static QuestionBlock create(Context ctx, ListenQuestion question) {
        return new QuestionBlock(ctx, question);
    }

    private static TextView option(Context ctx) {
        TextView v = new TextView(ctx);
        v.setTextSize(14f);
        v.setTextColor(0xFF1F2933);
        v.setLineSpacing(Ui.dp(ctx, 2), 1f);
        int p = Ui.dp(ctx, 12);
        v.setPadding(p, p, p, p);
        v.setBackgroundResource(R.drawable.f_bg_option);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    private static LinearLayout.LayoutParams optionParams(Context ctx, boolean topGap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (topGap) {
            lp.topMargin = Ui.dp(ctx, 8);
        } else {
            lp.topMargin = Ui.dp(ctx, 12);
        }
        return lp;
    }

    public ListenQuestion question() {
        return question;
    }

    public String answer() {
        return picker.selected();
    }

    public void setOnChange(Runnable r) {
        picker.setOnChange(r);
    }

    public void lock() {
        picker.setEnabledState(false);
    }

    public void reveal(String correct) {
        picker.reveal(picker.selected(), correct);
        picker.setEnabledState(false);
        String text;
        if (TextUtils.isEmpty(picker.selected())) {
            text = "未作答   正确答案 " + correct;
        } else if (correct.equalsIgnoreCase(picker.selected())) {
            text = "回答正确   正确答案 " + correct;
        } else {
            text = "回答错误   你选了 " + picker.selected() + "，正确答案 " + correct;
        }
        StringBuilder sb = new StringBuilder(text);
        if (!TextUtils.isEmpty(question.analysis)) {
            sb.append("\n\n").append(question.analysis);
        }
        resultView.setText(sb.toString());
        resultView.setVisibility(View.VISIBLE);
    }

    public void reset() {
        picker.reset();
        resultView.setVisibility(View.GONE);
    }
}
