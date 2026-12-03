package cn.edu.sicnu.cs.stu.baixinyuan.android_qimo;

import android.app.Application;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature.FeatureHost;

/**
 * 壳工程的唯一职责：装配。
 *
 * <p>整条链路是 {@code MainActivity/Ui -> FeatureHost.facade() -> DefaultStudyFacade -> BankApi + StoreApi}。
 * 三个小组各自只改自己模块内的文件，装配点永远只有这一处。
 */
public class Cet4App extends Application {

    private static DefaultStudyFacade facade;

    @Override
    public void onCreate() {
        super.onCreate();
        facade = new DefaultStudyFacade(this);
        FeatureHost.install(facade);
    }

    public static DefaultStudyFacade facade() {
        return facade;
    }
}
