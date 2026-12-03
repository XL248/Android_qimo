package cn.edu.sicnu.cs.stu.baixinyuan.android_qimo;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature.FeatureHost;

/**
 * 启动页：不承载任何业务，只负责把用户丢给前端模块的入口。
 * 已登录进首页，未登录进登录页（判断在 FeatureHost.start 里）。
 */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FeatureHost.start(this);
        finish();
    }
}
