package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Calendar;
import java.util.List;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StudyFacade;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ModuleStat;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.StudyStats;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.UserProfile;

/** 统计页：总分等级、分模块正确率、近 7 天柱状，末尾是退出登录与清空数据。 */
public final class ProfileActivity extends AppCompatActivity {

    private TextView user;
    private TextView level;
    private TextView score;
    private TextView overall;
    private LinearLayout moduleHost;
    private LinearLayout dayHost;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.f_activity_profile);

        ((TextView) findViewById(R.id.tv_bar_title)).setText("我的");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        user = findViewById(R.id.tv_user);
        level = findViewById(R.id.tv_level);
        score = findViewById(R.id.tv_score);
        overall = findViewById(R.id.tv_overall);
        moduleHost = findViewById(R.id.module_host);
        dayHost = findViewById(R.id.day_host);

        findViewById(R.id.btn_logout).setOnClickListener(v ->
                Ui.confirm(this, "退出登录", "下次需要重新输入账号密码。", this::logout));

        findViewById(R.id.btn_reset).setOnClickListener(v ->
                Ui.confirm(this, "清空练习数据", "答题记录、积分、错题、进度都会删除，账号本身保留。", this::reset));
    }

    @Override
    protected void onResume() {
        super.onResume();
        StudyFacade facade = FeatureHost.facade();
        Tasks.run(this, () -> {
            Snapshot s = new Snapshot();
            s.user = facade.currentUser();
            s.stats = facade.stats();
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
        StudyStats st = s.stats;
        if (u != null) {
            user.setText(u.username);
            level.setText(u.levelName + " · 累计 " + u.totalScore + " 分");
            score.setText(String.valueOf(u.totalScore));
        }

        if (st == null) {
            overall.setText("还没有练习记录。");
        } else {
            overall.setText("答题 " + st.totalAnswered + " 次，覆盖 " + st.distinctAnswered + " 道题\n"
                    + "答对 " + st.correctCount + " 次，正确率 " + st.accuracyText() + "\n"
                    + "近 7 天共作答 " + sum(st.last7Days) + " 次");
            renderModules(st.perModule);
            renderDays(st.last7Days);
        }
    }

    private void renderModules(List<ModuleStat> modules) {
        moduleHost.removeAllViews();
        if (modules == null || modules.isEmpty()) {
            return;
        }
        for (ModuleStat m : modules) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));

            TextView name = new TextView(this);
            name.setTextColor(0xFF1F2933);
            name.setTextSize(13f);
            name.setText(Ui.moduleName(m.module));
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView detail = new TextView(this);
            detail.setTextColor(0xFF5B6773);
            detail.setTextSize(12f);
            detail.setGravity(Gravity.END);
            detail.setText("答对 " + m.correctCount + " / " + m.distinctAnswered
                    + " 题 · " + m.accuracyPercent() + "%");
            detail.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1.6f));

            row.addView(name);
            row.addView(detail);
            moduleHost.addView(row);
        }
    }

    private void renderDays(int[] days) {
        dayHost.removeAllViews();
        if (days == null || days.length == 0) {
            return;
        }
        int max = 1;
        for (int v : days) {
            max = Math.max(max, v);
        }
        String[] labels = dayLabels(days.length);
        int barMax = Ui.dp(this, 82);

        for (int i = 0; i < days.length; i++) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            col.setLayoutParams(cp);

            TextView value = new TextView(this);
            value.setTextColor(0xFF5B6773);
            value.setTextSize(10f);
            value.setGravity(Gravity.CENTER);
            value.setText(days[i] == 0 ? "" : String.valueOf(days[i]));
            col.addView(value);

            TextView bar = new TextView(this);
            int h = Math.max(days[i] == 0 ? Ui.dp(this, 2) : Ui.dp(this, 6),
                    (int) (barMax * (days[i] / (float) max)));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 18), h);
            bar.setLayoutParams(bp);
            bar.setBackgroundResource(R.drawable.f_bg_primary);
            if (days[i] == 0) {
                bar.setAlpha(0.25f);
            }
            col.addView(bar);

            TextView label = new TextView(this);
            label.setTextColor(0xFF5B6773);
            label.setTextSize(10f);
            label.setGravity(Gravity.CENTER);
            label.setText(labels[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 4);
            col.addView(label, lp);

            dayHost.addView(col);
        }
    }

    private static String[] dayLabels(int n) {
        Calendar c = Calendar.getInstance();
        String[] names = {"日", "一", "二", "三", "四", "五", "六"};
        String[] out = new String[n];
        for (int i = n - 1; i >= 0; i--) {
            if (i == n - 1) {
                out[i] = "今天";
            } else {
                out[i] = names[c.get(Calendar.DAY_OF_WEEK) - 1];
            }
            c.add(Calendar.DAY_OF_MONTH, -1);
        }
        return out;
    }

    private void logout() {
        Tasks.run(this, () -> {
            FeatureHost.facade().logout();
            return null;
        }, (Object ignored, Throwable error) -> {
            Intent i = new Intent(this, LoginActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });
    }

    private void reset() {
        Tasks.run(this, () -> {
            FeatureHost.facade().resetLearningData();
            return null;
        }, (Object ignored, Throwable error) -> {
            if (error != null) {
                Ui.toast(this, error.getMessage());
                return;
            }
            Ui.toast(this, "已清空");
            onResume();
        });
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
    }
}
