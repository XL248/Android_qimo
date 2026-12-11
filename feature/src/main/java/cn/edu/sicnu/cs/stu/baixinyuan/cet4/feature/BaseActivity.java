package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ContractException;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StudyFacade;

/**
 * 所有页面的底座：统一主题、状态栏、返回键，以及「登录态失效就回登录页」的处理。
 *
 * <p>以前每个页面各自 findViewById(R.id.btn_back) 再 finish()，八处重复；
 * 现在只在 {@link #onCreate} 里调一次 {@link #bindBack()}。
 *
 * <p>主题在这里统一钉成 {@code Theme.Cet4.Page}，所以在壳工程的主题里不用逐个 Activity
 * 写 android:theme，也不会漏掉某个页面导致状态栏颜色不一致。
 */
public abstract class BaseActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        // 必须在 super.onCreate 之前，否则主题已经解析完，状态栏颜色改不动
        setTheme(R.style.Theme_Cet4_Page);
        super.onCreate(savedInstanceState);
    }

    /** 给顶栏的返回按钮挂上「关掉当前页」。布局里没有 btn_back 也不报错。 */
    protected void bindBack() {
        View back = findViewById(R.id.btn_back);
        if (back != null) {
            back.setOnClickListener(v -> finish());
        }
    }

    protected StudyFacade facade() {
        return FeatureHost.facade();
    }

    /** 登录态没了（换账号、被清数据），直接回登录页，不要停在空页面上。 */
    protected void backToLogin() {
        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    /**
     * 后台任务失败时的统一出口：登录态问题是「跳走」，其余是「提示一下」。
     *
     * @return true 表示已经处理（页面可能正在关闭），调用方直接 return 即可
     */
    protected boolean handleError(Throwable error) {
        if (error == null) {
            return false;
        }
        if (error instanceof ContractException
                && ((ContractException) error).code == ContractException.NOT_LOGGED_IN) {
            backToLogin();
            return true;
        }
        Ui.toast(this, readable(error));
        return true;
    }

    /** 给用户看的错误文案：契约异常带的是人话，其它异常不把堆栈信息抖出来。 */
    protected static String readable(Throwable error) {
        if (error instanceof ContractException) {
            String m = error.getMessage();
            return m == null || m.isEmpty() ? "操作失败" : m;
        }
        return "操作失败，稍后再试";
    }
}
