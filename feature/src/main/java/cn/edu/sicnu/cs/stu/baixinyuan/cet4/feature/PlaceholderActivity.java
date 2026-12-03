package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.BankReport;

/**
 * 骨架期的占位页：证明「壳工程 → FeatureHost → StudyFacade → BankApi/StoreApi」整条链路是通的。
 *
 * <p>它不是产品页面。老白写好登录页和首页后，把这个类删掉，并把
 * {@link FeatureHost#start(android.content.Context)} 改成真实路由。
 */
public class PlaceholderActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(24);
        box.setPadding(pad, pad, pad, pad);
        box.setBackgroundColor(Color.WHITE);

        box.addView(title("四级英语碎片化学习"));
        box.addView(sub("三层架构已就绪，业务内容待各组填充"));
        box.addView(gap());

        box.addView(row("约定层 :core:contract", "已冻结（模型 / 接口 / 积分规则）"));
        box.addView(row("装配层 :app", "已就绪（DefaultStudyFacade）"));
        box.addView(row("前端 :feature", "待实现 —— 老白"));
        box.addView(row("题库 :data:bank", "待实现 —— 老王"));
        box.addView(row("存储 :data:store", "待实现 —— 老何"));
        box.addView(gap());

        box.addView(row("题库状态", describeBank()));
        box.addView(gap());
        box.addView(sub("页面没写之前看到这个界面是正常的；每个模块的 README 里有各自的开工清单。"));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }

    private String describeBank() {
        try {
            BankReport r = FeatureHost.facade().bankReport();
            if (r == null) {
                return "未知";
            }
            if (r.ok) {
                return "就绪：阅读 " + r.readCount + " / 题组 " + r.groupCount
                        + " / 词条 " + r.dictWordCount;
            }
            return r.problems.isEmpty() ? "未就绪" : r.problems.get(0);
        } catch (RuntimeException e) {
            return "读取失败：" + e.getMessage();
        }
    }

    private TextView title(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        t.setTextColor(Color.parseColor("#1F3A93"));
        t.setGravity(Gravity.START);
        t.setPadding(0, 0, 0, dp(8));
        return t;
    }

    private TextView sub(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setTextColor(Color.parseColor("#666666"));
        t.setLineSpacing(dp(4), 1f);
        return t;
    }

    private TextView row(String name, String value) {
        TextView t = new TextView(this);
        t.setText(name + "\n" + value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setTextColor(Color.parseColor("#333333"));
        t.setPadding(0, dp(8), 0, dp(8));
        return t;
    }

    private android.view.View gap() {
        android.view.View v = new android.view.View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(12)));
        return v;
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
