package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ModuleType;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.DictEntry;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.FineSentence;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.JudgeResult;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenGroup;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenQuestion;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ProgressRecord;

/** 精听：逐句播放，带题目的句子要作答，答对 +4。 */
public final class FineListenActivity extends BaseActivity {

    private final Map<Integer, JudgeResult> done = new HashMap<>();
    private final AudioPlayer player = new AudioPlayer();

    private String groupId;
    private ListenGroup group;
    private List<FineSentence> sentences = new ArrayList<>();
    private int index;
    private File currentAudio;
    private QuestionBlock block;
    private boolean dragging;
    private boolean showingFull;

    private TextView progressView;
    private TextView enView;
    private TextView cnView;
    private TextView timeView;
    private TextView resultView;
    private TextView analysisView;
    private TextView fullBtn;
    private TextView submitBtn;
    private View resultBox;
    private LinearLayout questionHost;
    private SeekBar seekBar;
    private TextView playBtn;
    private TextView loopBtn;
    private TextView cnBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.f_activity_fine);

        groupId = getIntent().getStringExtra(ListenPracticeActivity.EXTRA_GROUP_ID);
        ((TextView) findViewById(R.id.tv_bar_title)).setText("精听");
        bindBack();

        progressView = findViewById(R.id.tv_sentence_progress);
        enView = findViewById(R.id.tv_sentence_en);
        cnView = findViewById(R.id.tv_sentence_cn);
        timeView = findViewById(R.id.tv_sentence_time);
        resultView = findViewById(R.id.tv_fine_result);
        analysisView = findViewById(R.id.tv_fine_analysis);
        resultBox = findViewById(R.id.result_box);
        questionHost = findViewById(R.id.question_host);
        seekBar = findViewById(R.id.seek_sentence);
        playBtn = findViewById(R.id.btn_play_sentence);
        loopBtn = findViewById(R.id.btn_loop);
        cnBtn = findViewById(R.id.btn_toggle_cn);
        fullBtn = findViewById(R.id.btn_play_full);
        submitBtn = findViewById(R.id.btn_submit_fine);

        // 正文可以点词查释义，和阅读页一致
        cnView.setVisibility(View.GONE);

        playBtn.setOnClickListener(v -> {
            player.toggle();
            syncPlayButton();
        });
        loopBtn.setOnClickListener(v -> {
            boolean on = !player.isLooping();
            player.setLooping(on);
            loopBtn.setText(on ? "循环 开" : "循环 关");
            loopBtn.setBackgroundResource(on ? R.drawable.f_chip_on : R.drawable.f_chip_off);
            loopBtn.setTextColor(on ? 0xFFFFFFFF : 0xFF1F3A93);
        });
        cnBtn.setOnClickListener(v -> {
            boolean show = cnView.getVisibility() != View.VISIBLE;
            cnView.setVisibility(show ? View.VISIBLE : View.GONE);
            cnBtn.setText(show ? R.string.f_hide_cn : R.string.f_show_cn);
        });
        fullBtn.setOnClickListener(v -> {
            if (showingFull) {
                // 再点一次回到本句
                showingFull = false;
                fullBtn.setText("整段");
                render(false);
            } else {
                playFull();
            }
        });

        findViewById(R.id.btn_prev_sentence).setOnClickListener(v -> move(-1));
        findViewById(R.id.btn_next_sentence).setOnClickListener(v -> move(1));
        submitBtn.setOnClickListener(v -> submitFine());

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    timeView.setText(Ui.clock(progress) + " / " + Ui.clock(player.durationMs()));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                dragging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                dragging = false;
                player.seekTo(bar.getProgress());
            }
        });

        player.setListener(new AudioPlayer.Listener() {
            @Override
            public void onPrepared(int durationMs) {
                seekBar.setMax(Math.max(durationMs, 1));
                timeView.setText("00:00 / " + Ui.clock(durationMs));
            }

            @Override
            public void onProgress(int positionMs) {
                if (!dragging) {
                    seekBar.setProgress(positionMs);
                }
                timeView.setText(Ui.clock(positionMs) + " / " + Ui.clock(player.durationMs()));
            }

            @Override
            public void onCompleted() {
                syncPlayButton();
            }

            @Override
            public void onError(String message) {
                syncPlayButton();
                Ui.toast(FineListenActivity.this, "音频播放失败：" + message);
            }
        });

        load();
    }

    private void load() {
        Tasks.run(this, () -> {
            ListenGroup g = facade().listenGroup(groupId);
            List<FineSentence> list = facade().fineSentences(groupId);
            ProgressRecord record = facade().progress(groupId);
            return new Object[]{g, list, record};
        }, (Object[] pack, Throwable error) -> {
            if (error != null) {
                if (!handleError(error)) {
                    finish();
                }
                return;
            }
            group = (ListenGroup) pack[0];
            sentences = (List<FineSentence>) pack[1];
            ProgressRecord record = (ProgressRecord) pack[2];
            if (sentences == null || sentences.isEmpty()) {
                Ui.alert(this, "没有句子", "这一组还没有精听句子。");
                finish();
                return;
            }
            if (record != null && record.module == ModuleType.FINE
                    && record.currentIndex >= 0 && record.currentIndex < sentences.size()) {
                index = record.currentIndex;
            }
            render(true);
        });
    }

    private void move(int delta) {
        int next = index + delta;
        if (next < 0) {
            Ui.toast(this, "已经是第一句");
            return;
        }
        if (next >= sentences.size()) {
            Ui.toast(this, "已经是最后一句");
            return;
        }
        index = next;
        showingFull = false;
        fullBtn.setText("整段");
        render(true);
    }

    /**
     * @param reloadAudio 换句时要把音频重新装进来；同句重绘（例如从整段切回）时不用，
     *                    否则会把正在播的进度打断
     */
    private void render(boolean reloadAudio) {
        FineSentence s = sentences.get(index);
        progressView.setText("第 " + (index + 1) + " / " + sentences.size() + " 句");
        // 点词查义：和阅读页同一套 WordSpans，句子里的词一样能点
        WordSpans.bind(enView, s.enText, this::lookupWord);
        cnView.setText(s.cnText);
        cnView.setVisibility(View.GONE);
        cnBtn.setText(R.string.f_show_cn);

        resultBox.setVisibility(View.GONE);
        questionHost.removeAllViews();
        block = null;

        if (s.hasQuestion()) {
            ListenQuestion q = facade().fineQuestionOf(groupId, s.orderNo);
            if (q != null) {
                block = QuestionBlock.create(this, q);
                questionHost.addView(block.root, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                JudgeResult r = done.get(s.orderNo);
                if (r != null) {
                    block.picker.select(r.userAnswer);
                    block.reveal(r.correctAnswer);
                    showResult(r);
                }
            } else {
                addTip("这一句没有配套题目。");
            }
        } else {
            addTip("这一句没有题目，跟着听、跟读就好。");
        }
        submitBtn.setEnabled(s.hasQuestion() && !done.containsKey(s.orderNo));
        submitBtn.setAlpha(submitBtn.isEnabled() ? 1f : 0.5f);
        submitBtn.setText(done.containsKey(s.orderNo) ? "已作答" : getString(R.string.f_submit));

        if (reloadAudio) {
            player.stop();
            playBtn.setText("▶");
            loadSentenceAudio(s);
            saveProgress();
        }
    }

    private void addTip(String text) {
        TextView tip = new TextView(this);
        tip.setText(text);
        tip.setTextColor(0xFF5B6773);
        tip.setTextSize(13f);
        int p = Ui.dp(this, 12);
        tip.setPadding(p, p, p, p);
        tip.setBackgroundResource(R.drawable.f_bg_card);
        questionHost.addView(tip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void lookupWord(String raw) {
        Tasks.run(this, () -> facade().lookupWord(raw), (DictEntry entry, Throwable error) -> {
            if (error != null || entry == null) {
                Ui.toast(this, raw + "：词库里还没有这个词");
                return;
            }
            Ui.alert(this, entry.word, Ui.dictText(entry));
        });
    }

    private void syncPlayButton() {
        playBtn.setText(player.isPlaying() ? "❚❚" : "▶");
    }

    private void loadSentenceAudio(FineSentence s) {
        currentAudio = null;
        seekBar.setProgress(0);
        seekBar.setMax(1);
        timeView.setText("00:00 / 00:00");
        Tasks.run(this, () -> AudioAssets.get(this, facade(), s.audioPath), (File file, Throwable error) -> {
            if (error != null) {
                Ui.toast(this, "音频没能准备好：" + error.getMessage());
                return;
            }
            currentAudio = file;
            player.load(file);
            syncPlayButton();
        });
    }

    private void playFull() {
        if (group == null) {
            return;
        }
        Tasks.run(this, () -> AudioAssets.get(this, facade(), group.audioPath), (File file, Throwable error) -> {
            if (error != null) {
                Ui.toast(this, "音频没能准备好：" + error.getMessage());
                return;
            }
            showingFull = true;
            fullBtn.setText("回到本句");
            player.play(file);
            syncPlayButton();
        });
    }

    private void submitFine() {
        final FineSentence s = sentences.get(index);
        if (block == null) {
            Ui.toast(this, "这一句没有题目");
            return;
        }
        if (done.containsKey(s.orderNo)) {
            Ui.toast(this, "这句已经答过了");
            return;
        }
        String answer = block.answer();
        if (TextUtils.isEmpty(answer)) {
            Ui.toast(this, "先选一个答案");
            return;
        }
        submitBtn.setEnabled(false);
        submitBtn.setAlpha(0.5f);
        Tasks.run(this, () -> facade().submitFine(groupId, s.orderNo, answer), (JudgeResult r, Throwable error) -> {
            if (error != null) {
                submitBtn.setEnabled(true);
                submitBtn.setAlpha(1f);
                handleError(error);
                return;
            }
            done.put(s.orderNo, r);
            block.reveal(r.correctAnswer);
            showResult(r);
            submitBtn.setText("已作答");
            if (r.scoreDelta > 0) {
                Ui.toast(this, "答对了，+" + r.scoreDelta + " 分");
            } else if (!r.correct) {
                Ui.toast(this, "答错了，已收进错题本");
            }
        });
    }

    private void showResult(JudgeResult r) {
        resultView.setText(r.correct ? "回答正确" : "回答错误");
        resultView.setTextColor(r.correct ? 0xFF2E7D32 : 0xFFC62828);
        StringBuilder sb = new StringBuilder();
        if (!TextUtils.isEmpty(r.analysis)) {
            sb.append(r.analysis);
        }
        if (r.sentenceRef > 0) {
            if (sb.length() > 0) {
                sb.append("\n\n");
            }
            sb.append("答案对应第 ").append(r.sentenceRef).append(" 句音频。");
        }
        analysisView.setText(sb.toString());
        analysisView.setVisibility(sb.length() == 0 ? View.GONE : View.VISIBLE);
        resultBox.setVisibility(View.VISIBLE);
    }

    private void saveProgress() {
        final int at = index;
        Tasks.run(() -> {
            facade().saveProgress(groupId, ModuleType.FINE, at, 0);
            return null;
        }, (Object ignored, Throwable error) -> {
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        player.pause();
        syncPlayButton();
        if (player.isPrepared()) {
            final int position = player.positionMs();
            Tasks.run(() -> {
                facade().saveProgress(groupId, ModuleType.FINE, index, position);
                return null;
            }, (Object ignored, Throwable error) -> {
            });
        }
    }

    @Override
    protected void onDestroy() {
        player.release();
        super.onDestroy();
    }
}
