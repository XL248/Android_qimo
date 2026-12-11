package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;


import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.Policy;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.BankReport;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.StudyStats;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.UserProfile;

/** 首页：等级积分、今日目标、四个入口。 */
public final class HomeActivity extends BaseActivity {

    /** 今日目标题数：达标后进度条满，文案也换一句。 */
    private static final int DAILY_GOAL = 10;

    private TextView hello;
    private TextView helloSub;
    private TextView score;
    private TextView level;
    private TextView today;
    private TextView errorCount;
    private TextView bankStatus;
    private ProgressBar todayBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.f_activity_home);

        hello = findViewById(R.id.tv_hello);
        helloSub = findViewById(R.id.tv_hello_sub);
        score = findViewById(R.id.tv_score);
        level = findViewById(R.id.tv_level);
        today = findViewById(R.id.tv_today);
        errorCount = findViewById(R.id.tv_error_count);
        bankStatus = findViewById(R.id.tv_bank_status);
        todayBar = findViewById(R.id.pb_today);

        findViewById(R.id.btn_read).setOnClickListener(v ->
                startActivity(new Intent(this, ReadPracticeActivity.class)));
        findViewById(R.id.btn_listen).setOnClickListener(v -> openGroups(
                ListenGroupListActivity.MODE_LISTEN));
        findViewById(R.id.btn_fine).setOnClickListener(v -> openGroups(
                ListenGroupListActivity.MODE_FINE));
        findViewById(R.id.btn_errors).setOnClickListener(v ->
                startActivity(new Intent(this, ErrorBookActivity.class)));
        findViewById(R.id.btn_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

    private void openGroups(int mode) {
        Intent i = new Intent(this, ListenGroupListActivity.class);
        i.putExtra(ListenGroupListActivity.EXTRA_MODE, mode);
        startActivity(i);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Tasks.run(this, () -> {
            Snapshot s = new Snapshot();
            s.user = facade().currentUser();
            s.stats = facade().stats();
            s.openErrors = facade().errors(0).size();
            s.bank = facade().bankReport();
            return s;
        }, (Snapshot s, Throwable error) -> {
            if (handleError(error)) {
                return;
            }
            render(s);
        });
    }

    private void render(Snapshot s) {
        UserProfile u = s.user;
        if (u != null) {
            hello.setText("你好，" + u.username);
            String cls = classify(u.totalScore);
            level.setText(cls.equals(u.levelName) ? u.levelName : (u.levelName + " · " + cls));
        }
        score.setText(String.valueOf(u == null ? 0 : u.totalScore));

        StudyStats st = s.stats;
        if (st != null) {
            helloSub.setText("已答 " + st.distinctAnswered + " 题 · 正确率 " + st.accuracyText());
            int todayCount = st.last7Days != null && st.last7Days.length > 0
                    ? st.last7Days[st.last7Days.length - 1] : 0;
            renderToday(todayCount, st.totalAnswered);
        } else {
            helloSub.setText("");
            renderToday(0, 0);
        }

        if (s.openErrors <= 0) {
            errorCount.setVisibility(View.GONE);
        } else {
            errorCount.setVisibility(View.VISIBLE);
            errorCount.setText("待订正 " + s.openErrors);
        }

        BankReport r = s.bank;
        if (r == null) {
            bankStatus.setText("");
        } else if (r.ok) {
            bankStatus.setText("题库 " + r.version + " · 阅读 " + r.readCount + " 篇 · 听力 " + r.groupCount
                    + " 组 · 精听 " + r.sentenceCount + " 句 · 词典 " + r.dictWordCount + " 词");
        } else {
            bankStatus.setText("题库校验未通过：" + (r.problems.isEmpty() ? "未知问题" : r.problems.get(0)));
        }
    }

    /** 今日目标：today 是近七天数组的最后一格，超过目标按满格算。 */
    private void renderToday(int todayCount, int totalAnswered) {
        int done = Math.min(todayCount, DAILY_GOAL);
        todayBar.setProgress(done * 100 / DAILY_GOAL);
        if (totalAnswered == 0) {
            today.setText(getString(R.string.f_home_goal, 0, DAILY_GOAL) + "，先来一篇阅读吧");
        } else if (todayCount >= DAILY_GOAL) {
            today.setText(getString(R.string.f_home_goal_done) + "（今天 " + todayCount + " 题）");
        } else {
            today.setText(getString(R.string.f_home_goal, todayCount, DAILY_GOAL));
        }
    }

    /** 等级名统一走契约层的 Policy，别在前端再抄一份阈值。 */
    private static String classify(int total) {
        return Policy.levelName(total);
    }

    private static final class Snapshot {
        UserProfile user;
        StudyStats stats;
        int openErrors;
        BankReport bank;
    }
}
