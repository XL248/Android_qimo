package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.Policy;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StudyFacade;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ErrorItem;

/** 错题本：按模块筛选，点开可看解析，未订正的能标记订正（+1 分）。 */
public final class ErrorBookActivity extends AppCompatActivity {

    private final List<ErrorItem> items = new ArrayList<>();
    private final TextView[] tabs = new TextView[4];
    private ErrorAdapter adapter;
    private int filter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.f_activity_errors);

        ((TextView) findViewById(R.id.tv_bar_title)).setText("错题本");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        tabs[0] = findViewById(R.id.tab_all);
        tabs[1] = findViewById(R.id.tab_read);
        tabs[2] = findViewById(R.id.tab_listen);
        tabs[3] = findViewById(R.id.tab_fine);
        for (int i = 0; i < tabs.length; i++) {
            final int module = i;
            tabs[i].setOnClickListener(v -> {
                filter = module;
                paintTabs();
                load();
            });
        }
        paintTabs();

        ListView list = findViewById(R.id.lv_errors);
        adapter = new ErrorAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> open(items.get(position)));

        load();
    }

    private void paintTabs() {
        for (int i = 0; i < tabs.length; i++) {
            boolean on = i == filter;
            tabs[i].setBackgroundResource(on ? R.drawable.f_bg_chip_on : R.drawable.f_bg_chip);
            tabs[i].setTextColor(on ? 0xFFFFFFFF : 0xFF1F3A93);
        }
    }

    private void load() {
        StudyFacade facade = FeatureHost.facade();
        int module = filter;
        Tasks.run(this, () -> facade.errors(module), (List<ErrorItem> list, Throwable error) -> {
            if (error != null) {
                Ui.toast(this, error.getMessage());
                return;
            }
            items.clear();
            if (list != null) {
                items.addAll(list);
            }
            adapter.notifyDataSetChanged();
            boolean empty = items.isEmpty();
            findViewById(R.id.tv_empty).setVisibility(empty ? View.VISIBLE : View.GONE);
            findViewById(R.id.lv_errors).setVisibility(empty ? View.GONE : View.VISIBLE);
        });
    }

    private void open(ErrorItem item) {
        StringBuilder sb = new StringBuilder();
        sb.append(item.questionStem == null ? "" : item.questionStem).append("\n\n");
        sb.append("你的答案：").append(TextUtils.isEmpty(item.wrongAnswer) ? "未作答" : item.wrongAnswer).append("\n");
        sb.append("正确答案：").append(item.correctAnswer).append("\n");
        sb.append("答错 ").append(item.wrongTimes).append(" 次");
        if (!TextUtils.isEmpty(item.source)) {
            sb.append("\n来源：").append(item.source);
        }

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(Ui.moduleName(item.module) + " · 错题")
                .setMessage(sb.toString())
                .setNegativeButton("关闭", null);
        if (item.status == Policy.ERROR_OPEN) {
            b.setPositiveButton("标记已订正", (d, w) -> fix(item));
        }
        b.show();
    }

    private void fix(ErrorItem item) {
        StudyFacade facade = FeatureHost.facade();
        Tasks.run(this, () -> facade.fixError(item.qId), (Boolean ok, Throwable error) -> {
            if (error != null) {
                Ui.toast(this, error.getMessage());
                return;
            }
            if (ok != null && ok) {
                Ui.toast(this, "已订正，+1 分");
            } else {
                Ui.toast(this, "这条状态变了，刷新看看");
            }
            load();
        });
    }

    private String subtitleOf(ErrorItem item) {
        return "你选 " + (TextUtils.isEmpty(item.wrongAnswer) ? "—" : item.wrongAnswer)
                + " · 正确 " + item.correctAnswer;
    }

    private final class ErrorAdapter extends BaseAdapter {

        private final LayoutInflater inflater = LayoutInflater.from(ErrorBookActivity.this);
        private final SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = inflater.inflate(R.layout.f_item_error, parent, false);
            }
            ErrorItem item = items.get(position);
            ((TextView) v.findViewById(R.id.tv_row_module)).setText(Ui.moduleName(item.module));
            TextView status = v.findViewById(R.id.tv_row_status);
            boolean open = item.status == Policy.ERROR_OPEN;
            status.setText(open ? "待订正" : "已订正");
            status.setTextColor(open ? 0xFFC62828 : 0xFF2E7D32);
            ((TextView) v.findViewById(R.id.tv_row_times)).setText("错 " + item.wrongTimes + " 次 · "
                    + fmt.format(new Date(item.lastTime)));
            ((TextView) v.findViewById(R.id.tv_row_stem)).setText(item.questionStem);
            ((TextView) v.findViewById(R.id.tv_row_answers)).setText(subtitleOf(item));
            return v;
        }
    }
}
