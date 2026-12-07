package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StudyFacade;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenGroup;

/** 听力 / 精听共用的题组列表。 */
public final class ListenGroupListActivity extends AppCompatActivity {

    public static final String EXTRA_MODE = "mode";
    public static final int MODE_LISTEN = 1;
    public static final int MODE_FINE = 2;

    private int mode = MODE_LISTEN;
    private RowAdapter<ListenGroup> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.f_activity_group_list);

        mode = getIntent().getIntExtra(EXTRA_MODE, MODE_LISTEN);
        boolean fine = mode == MODE_FINE;

        TextView bar = findViewById(R.id.tv_bar_title);
        bar.setText(fine ? "精听" : "听力");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.tv_hint)).setText(fine
                ? "逐句听写，每句可循环，带题目的句子要作答。"
                : "整段听，听完再答，一次提交整组。");

        ListView list = findViewById(R.id.lv_groups);
        adapter = new RowAdapter<>(this, new RowAdapter.Binder<ListenGroup>() {
            @Override
            public String title(ListenGroup g) {
                return g.source + " · " + g.typeName();
            }

            @Override
            public String subtitle(ListenGroup g) {
                return Ui.duration(g.durationMs) + " · " + g.sentenceCount + " 句";
            }
        });
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            ListenGroup g = adapter.itemAt(position);
            if (g == null) {
                return;
            }
            Intent i = new Intent(this, fine ? FineListenActivity.class : ListenPracticeActivity.class);
            i.putExtra(ListenPracticeActivity.EXTRA_GROUP_ID, g.groupId);
            startActivity(i);
        });

        load(fine);
    }

    private void load(boolean fine) {
        StudyFacade facade = FeatureHost.facade();
        Tasks.run(this, () -> {
            List<ListenGroup> all = facade.listenGroups(0);
            if (!fine) {
                return all;
            }
            List<ListenGroup> keep = new ArrayList<>();
            for (ListenGroup g : all) {
                if (g.fineSupported()) {
                    keep.add(g);
                }
            }
            return keep;
        }, (List<ListenGroup> groups, Throwable error) -> {
            if (error != null) {
                Ui.toast(this, error.getMessage());
                return;
            }
            adapter.submit(groups);
            boolean empty = groups == null || groups.isEmpty();
            findViewById(R.id.tv_empty).setVisibility(empty ? View.VISIBLE : View.GONE);
            findViewById(R.id.lv_groups).setVisibility(empty ? View.GONE : View.VISIBLE);
        });
    }
}
