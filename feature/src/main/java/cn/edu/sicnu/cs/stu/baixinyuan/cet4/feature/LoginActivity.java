package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ContractException;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StudyFacade;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.UserProfile;

/** 登录 / 注册。登录成功或自动登录成功都直接进首页。 */
public final class LoginActivity extends AppCompatActivity {

    private EditText account;
    private EditText password;
    private CheckBox remember;
    private TextView tips;
    private TextView login;
    private TextView register;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.f_activity_login);

        account = findViewById(R.id.et_account);
        password = findViewById(R.id.et_password);
        remember = findViewById(R.id.cb_remember);
        tips = findViewById(R.id.tv_tips);
        login = findViewById(R.id.btn_login);
        register = findViewById(R.id.btn_register);

        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        StudyFacade facade = FeatureHost.facade();
        if (facade.currentUserId() > 0) {
            enterHome();
            return;
        }
        if (facade.tryAutoLogin() != null) {
            enterHome();
            return;
        }

        login.setOnClickListener(v -> doLogin(false));
        register.setOnClickListener(v -> doLogin(true));
    }

    private void doLogin(boolean isRegister) {
        String u = account.getText().toString().trim();
        String p = password.getText().toString();
        if (TextUtils.isEmpty(u) || TextUtils.isEmpty(p)) {
            tips.setText("账号和密码都要填");
            return;
        }
        boolean keep = remember.isChecked();
        setBusy(true, isRegister ? "注册中…" : "登录中…");

        StudyFacade facade = FeatureHost.facade();
        Tasks.run(this, () -> {
            if (isRegister) {
                facade.register(u, p);
            }
            return facade.login(u, p, keep);
        }, (UserProfile profile, Throwable error) -> {
            setBusy(false, null);
            if (error != null) {
                tips.setText(readable(error));
                return;
            }
            enterHome();
        });
    }

    private static String readable(Throwable error) {
        if (error instanceof ContractException) {
            String m = error.getMessage();
            return TextUtils.isEmpty(m) ? "操作失败" : m;
        }
        String m = error.getMessage();
        return TextUtils.isEmpty(m) ? "操作失败，稍后再试" : m;
    }

    private void setBusy(boolean busy, String hint) {
        login.setEnabled(!busy);
        register.setEnabled(!busy);
        tips.setText(hint == null ? "" : hint);
    }

    private void enterHome() {
        startActivity(new Intent(this, HomeActivity.class));
        finish();
    }
}
