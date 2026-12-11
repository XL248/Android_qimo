package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.DictEntry;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.JudgeResult;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ReadQuestion;

/** 阅读：一屏一篇，先读后做，可点词查义。 */
public final class ReadPracticeActivity extends BaseActivity {

    private final Map<String, JudgeResult> judged = new HashMap<>();

    private List<ReadQuestion> questions = new ArrayList<>();
    private int index;

    private TextView progress;
    private TextView source;
    private TextView article;
    private TextView articleCn;
    private TextView translate;
    private TextView questionView;
    private TextView resultTitle;
    private TextView analysis;
    private TextView keySentence;
    private TextView submitBtn;
    private View resultBox;
    private OptionPicker picker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.f_activity_read);

        ((TextView) findViewById(R.id.tv_bar_title)).setText("阅读理解");
        bindBack();

        progress = findViewById(R.id.tv_progress);
        source = findViewById(R.id.tv_source);
        article = findViewById(R.id.tv_article);
        articleCn = findViewById(R.id.tv_article_cn);
        translate = findViewById(R.id.btn_translate);
        questionView = findViewById(R.id.tv_question);
        resultTitle = findViewById(R.id.tv_result_title);
        analysis = findViewById(R.id.tv_analysis);
        keySentence = findViewById(R.id.tv_key_sentence);
        resultBox = findViewById(R.id.result_box);
        submitBtn = findViewById(R.id.btn_submit);
        picker = OptionPicker.attach(
                findViewById(R.id.opt_a), findViewById(R.id.opt_b),
                findViewById(R.id.opt_c), findViewById(R.id.opt_d));

        translate.setOnClickListener(v -> {
            boolean show = articleCn.getVisibility() != View.VISIBLE;
            articleCn.setVisibility(show ? View.VISIBLE : View.GONE);
            translate.setText(show ? R.string.f_hide_cn : R.string.f_show_cn);
        });

        findViewById(R.id.btn_prev).setOnClickListener(v -> {
            if (index > 0) {
                index--;
                render();
            } else {
                Ui.toast(this, "已经是第一篇");
            }
        });
        findViewById(R.id.btn_next).setOnClickListener(v -> {
            if (index < questions.size() - 1) {
                index++;
                render();
            } else {
                Ui.toast(this, "已经是最后一篇");
            }
        });
        submitBtn.setOnClickListener(v -> submit());

        load();
    }

    private void load() {
        Tasks.run(this, facade()::readQuestions, (List<ReadQuestion> list, Throwable error) -> {
            if (handleError(error)) {
                return;
            }
            questions = list == null ? new ArrayList<>() : list;
            if (questions.isEmpty()) {
                Ui.alert(this, "没有题目", "题库里还没有阅读题。");
                finish();
                return;
            }
            index = 0;
            render();
        });
    }

    private void render() {
        ReadQuestion q = questions.get(index);
        progress.setText("第 " + (index + 1) + " / " + questions.size() + " 篇");
        source.setText(q.source);

        articleCn.setVisibility(View.GONE);
        translate.setText(R.string.f_show_cn);
        WordSpans.bind(article, q.articleEn, this::lookup);
        articleCn.setText(q.articleCn);

        questionView.setText(q.questionEn);
        picker.reset();
        picker.setEnabledState(true);
        picker.bindOptions(q.optionA, q.optionB, q.optionC, q.optionD);

        JudgeResult done = judged.get(q.qId);
        if (done != null) {
            picker.select(done.userAnswer);
            picker.reveal(done.userAnswer, done.correctAnswer);
            showResult(done);
            setSubmitDone();
        } else {
            resultBox.setVisibility(View.GONE);
            setSubmitIdle();
        }
    }

    /** 交过之后提交键变成灰色「已提交」，避免用户重复点。 */
    private void setSubmitDone() {
        submitBtn.setText(R.string.f_submitted);
        submitBtn.setEnabled(false);
        submitBtn.setBackgroundResource(R.drawable.f_btn_primary);
    }

    private void setSubmitIdle() {
        submitBtn.setText(R.string.f_submit);
        submitBtn.setEnabled(true);
        submitBtn.setBackgroundResource(R.drawable.f_btn_primary);
    }

    private void submit() {
        String answer = picker.selected();
        if (TextUtils.isEmpty(answer)) {
            Ui.toast(this, getString(R.string.f_tip_no_pick));
            return;
        }
        ReadQuestion q = questions.get(index);
        if (judged.containsKey(q.qId)) {
            Ui.toast(this, getString(R.string.f_tip_done));
            return;
        }
        Tasks.run(this, () -> facade().submitRead(q.qId, answer), (JudgeResult r, Throwable error) -> {
            if (handleError(error)) {
                return;
            }
            judged.put(q.qId, r);
            picker.reveal(r.userAnswer, r.correctAnswer);
            showResult(r);
            setSubmitDone();
            if (r.scoreDelta > 0) {
                Ui.toast(this, "答对了，+" + r.scoreDelta + " 分");
            } else if (r.correct) {
                Ui.toast(this, "答对了，这题之前已经计过分");
            } else {
                Ui.toast(this, "答错了，已收进错题本");
            }
        });
    }

    private void showResult(JudgeResult r) {
        resultTitle.setText(r.correct ? R.string.f_result_right : R.string.f_result_wrong);
        resultTitle.setTextColor(r.correct ? 0xFF2E7D32 : 0xFFC62828);
        analysis.setText(r.analysis);
        boolean hasKey = !TextUtils.isEmpty(r.keySentence);
        keySentence.setVisibility(hasKey ? View.VISIBLE : View.GONE);
        if (hasKey) {
            keySentence.setText("关键句：" + r.keySentence);
        }
        resultBox.setVisibility(View.VISIBLE);
    }

    private void lookup(String word) {
        Tasks.run(this, () -> facade().lookupWord(word), (DictEntry entry, Throwable error) -> {
            if (error != null) {
                handleError(error);
                return;
            }
            if (entry == null) {
                Ui.alert(this, word, getString(R.string.f_word_missing));
                return;
            }
            Ui.alert(this, entry.word, Ui.dictText(entry));
        });
    }
}
