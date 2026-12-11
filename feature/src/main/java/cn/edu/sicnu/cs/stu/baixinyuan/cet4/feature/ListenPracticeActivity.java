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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ModuleType;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.JudgeResult;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenGroup;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenQuestion;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ProgressRecord;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.SubmitOutcome;

/** 整体听力：整段音频 + 多题，一次提交整组。 */
public final class ListenPracticeActivity extends BaseActivity {

    public static final String EXTRA_GROUP_ID = "group_id";

    private static final float[] SPEEDS = {1.0f, 1.25f, 1.5f};

    private final List<QuestionBlock> blocks = new ArrayList<>();
    private final Map<String, String> answers = new HashMap<>();
    private final AudioPlayer player = new AudioPlayer();

    private String groupId;
    private ListenGroup group;
    private List<ListenQuestion> questions = new ArrayList<>();
    private File audio;
    private boolean submitted;
    private int speedIndex;
    private boolean dragging;

    private TextView playBtn;
    private TextView timeView;
    private TextView scriptView;
    private TextView speedView;
    private TextView stateView;
    private TextView submitBtn;
    private SeekBar seekBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.f_activity_listen);

        groupId = getIntent().getStringExtra(EXTRA_GROUP_ID);
        ((TextView) findViewById(R.id.tv_bar_title)).setText("听力");
        bindBack();

        playBtn = findViewById(R.id.btn_play);
        timeView = findViewById(R.id.tv_time);
        scriptView = findViewById(R.id.tv_script);
        speedView = findViewById(R.id.tv_speed);
        stateView = findViewById(R.id.tv_answer_state);
        submitBtn = findViewById(R.id.btn_submit_all);
        seekBar = findViewById(R.id.seek);

        playBtn.setOnClickListener(v -> {
            player.toggle();
            syncPlayButton();
        });
        findViewById(R.id.btn_replay).setOnClickListener(v -> {
            if (player.isPrepared()) {
                player.seekTo(0);
                if (!player.isPlaying()) {
                    player.resume();
                }
            } else {
                Ui.toast(this, "音频还在准备");
            }
        });
        findViewById(R.id.btn_script).setOnClickListener(v -> {
            boolean show = scriptView.getVisibility() != View.VISIBLE;
            scriptView.setVisibility(show ? View.VISIBLE : View.GONE);
            ((TextView) v).setText(show ? "原文 收起" : "原文");
        });
        speedView.setOnClickListener(v -> {
            speedIndex = (speedIndex + 1) % SPEEDS.length;
            player.setSpeed(SPEEDS[speedIndex]);
            speedView.setText(String.format(java.util.Locale.US, "%.2fx", SPEEDS[speedIndex]));
        });
        submitBtn.setOnClickListener(v -> submit());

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
                seekBar.setProgress(0);
            }

            @Override
            public void onError(String message) {
                syncPlayButton();
                Ui.toast(ListenPracticeActivity.this, "音频播放失败：" + message);
            }
        });

        load();
    }

    private void load() {
        Tasks.run(this, () -> {
            ListenGroup g = facade().listenGroup(groupId);
            List<ListenQuestion> qs = facade().listenQuestions(groupId);
            return new Object[]{g, qs};
        }, (Object[] pack, Throwable error) -> {
            if (error != null) {
                if (!handleError(error)) {
                    finish();
                }
                return;
            }
            group = (ListenGroup) pack[0];
            questions = (List<ListenQuestion>) pack[1];
            if (group == null || questions == null || questions.isEmpty()) {
                Ui.alert(this, "没有题目", "这一组还没有听力题。");
                finish();
                return;
            }
            renderHead();
            renderQuestions();
            prepareAudio();
        });
    }

    private void renderHead() {
        ((TextView) findViewById(R.id.tv_source)).setText(group.source + " · " + group.typeName()
                + " · " + Ui.duration(group.durationMs));
        scriptView.setText(group.scriptEn);
        stateView.setText("0 / " + questions.size() + " 已选");
    }

    private void renderQuestions() {
        LinearLayout host = findViewById(R.id.question_host);
        host.removeAllViews();
        blocks.clear();
        for (int i = 0; i < questions.size(); i++) {
            ListenQuestion q = questions.get(i);
            QuestionBlock block = QuestionBlock.create(this, q);
            block.setOnChange(() -> {
                answers.clear();
                int filled = 0;
                for (QuestionBlock b : blocks) {
                    String a = b.answer();
                    if (!TextUtils.isEmpty(a)) {
                        answers.put(b.question().qId, a);
                        filled++;
                    }
                }
                if (!submitted) {
                    stateView.setText(filled + " / " + questions.size() + " 已选");
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                lp.topMargin = Ui.dp(this, 12);
            }
            host.addView(block.root, lp);
            blocks.add(block);
        }
    }

    private void syncPlayButton() {
        playBtn.setText(player.isPlaying() ? "❚❚" : "▶");
    }

    private void prepareAudio() {
        playBtn.setEnabled(false);
        playBtn.setAlpha(0.5f);
        Tasks.run(this, () -> AudioAssets.get(this, facade(), group.audioPath), (File file, Throwable error) -> {
            if (error != null) {
                playBtn.setEnabled(true);
                playBtn.setAlpha(1f);
                Ui.toast(this, "音频没能准备好：" + error.getMessage());
                return;
            }
            audio = file;
            Tasks.run(this, () -> facade().progress(groupId), (ProgressRecord record, Throwable ignored) -> {
                int startMs = (record != null && record.playedMs > 0) ? (int) record.playedMs : 0;
                player.load(audio, startMs);
                playBtn.setEnabled(true);
                playBtn.setAlpha(1f);
            });
        });
    }

    private void submit() {
        if (submitted) {
            Ui.toast(this, "这一组已经交过了");
            return;
        }
        if (answers.isEmpty()) {
            Ui.toast(this, "至少先答一题");
            return;
        }
        if (answers.size() < questions.size()) {
            Ui.confirm(this, "还有题没答",
                    "还有 " + (questions.size() - answers.size()) + " 题没选，确定提交这一组吗？",
                    this::doSubmit);
        } else {
            doSubmit();
        }
    }

    private void doSubmit() {
        submitted = true;
        submitBtn.setEnabled(false);
        submitBtn.setAlpha(0.5f);
        submitBtn.setText("提交中…");
        Map<String, String> payload = new LinkedHashMap<>(answers);
        Tasks.run(this, () -> facade().submitListen(groupId, payload), (SubmitOutcome outcome, Throwable error) -> {
            submitBtn.setEnabled(true);
            submitBtn.setAlpha(1f);
            if (error != null) {
                submitted = false;
                submitBtn.setText("提交本组");
                if (!handleError(error)) {
                    return;
                }
                return;
            }
            submitBtn.setText("已提交");
            for (QuestionBlock b : blocks) {
                JudgeResult r = outcome.resultOf(b.question().qId);
                if (r != null) {
                    b.reveal(r.correctAnswer);
                }
                b.lock();
            }
            stateView.setText("正确 " + outcome.correctCount() + " / " + outcome.total()
                    + " · +" + outcome.totalDelta + " 分 · 总分 " + outcome.totalScoreAfter);
            Ui.alert(this, "本组完成",
                    "答对 " + outcome.correctCount() + " 题，共 " + outcome.total() + " 题。\n"
                            + "本次 +" + outcome.totalDelta + " 分，当前总分 " + outcome.totalScoreAfter
                            + "（" + outcome.levelName + "）。");
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        player.pause();
        syncPlayButton();
        int position = player.positionMs();
        if (position > 0) {
            Tasks.run(() -> {
                facade().saveProgress(groupId, ModuleType.LISTEN, 0, position);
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
