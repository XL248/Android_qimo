package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StudyFacade;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.BankReport;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.StudyStats;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.UserProfile;

/** 首页：等级积分、今日量、四个入口。 */
public final class HomeActivity extends AppCompatActivity {

    private TextView hello;
    private TextView helloSub;
    private TextView score;
    private TextView level;
    private TextView today;
    private TextView errorCount;
    private TextView bankStatus;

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

        findViewById(R.id.btn_read).setOnClickListener(v ->
                startActivity(new Intent(this, ReadPracticeActivity.class)));
        findViewById(R.id.btn_listen).setOnClickListener(v -> {
            Intent i = new Intent(this, ListenGroupListActivity.class);
            i.putExtra(ListenGroupListActivity.EXTRA_MODE, ListenGroupListActivity.MODE_LISTEN);
            startActivity(i);
        });
        findViewById(R.id.btn_fine).setOnClickListener(v -> {
            Intent i = new Intent(this, ListenGroupListActivity.class);
            i.putExtra(ListenGroupListActivity.EXTRA_MODE, ListenGroupListActivity.MODE_FINE);
            startActivity(i);
        });
        findViewById(R.id.btn_errors).setOnClickListener(v ->
                startActivity(new Intent(this, ErrorBookActivity.class)));
        findViewById(R.id.btn_profile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        StudyFacade facade = FeatureHost.facade();
        Tasks.run(this, () -> {
            Snapshot s = new Snapshot();
            s.user = facade.currentUser();
            s.stats = facade.stats();
            s.openErrors = facade.errors(0).size();
            s.bank = facade.bankReport();
            return s;
        }, (Snapshot s, Throwable error) -> {
            if (error != null) {
                startActivity(new Intent(this, LoginActivity.class));
                finish();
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
            helloSub.setText("已答 " + st.distinctAnswered + " 题 · 正确率 " + st.accuracyText()
                    + " · 近 7 天 " + sum(st.last7Days) + " 题");
            today.setText(st.totalAnswered == 0 ? "今天还没开始，先来一篇阅读吧" : "累计作答 " + st.totalAnswered + " 次");
        } else {
            helloSub.setText("");
            today.setText("");
        }

        errorCount.setText(s.openErrors == 0 ? "没有待订正" : ("待订正 " + s.openErrors));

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

    private static String classify(int total) {
        if (total >= 201) {
            return "冲刺阶段";
        }
        if (total >= 51) {
            return "稳步备考";
        }
        return "新手";
    }

    private static int sum(int[] arr) {
        if (arr == null) {
            return 0;
        }
        int n = 0;
        for (int v : arr) {
            n += v;
        }
        return n;
    }

    private static final class Snapshot {
        UserProfile user;
        StudyStats stats;
        int openErrors;
        BankReport bank;
    }
}
