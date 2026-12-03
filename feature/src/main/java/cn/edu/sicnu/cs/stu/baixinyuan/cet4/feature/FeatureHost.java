package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.content.Context;
import android.content.Intent;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ContractException;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StudyFacade;

/**
 * 前端模块的唯一入口，也是「装配层」和「页面层」之间唯一的桥。
 *
 * <p>壳工程在 {@code Cet4App} 里调一次 {@link #install(StudyFacade)}，
 * 之后所有页面都通过 {@link #facade()} 取数据，不许直接 new 任何后端实现。
 *
 * <p><b>老白要做的第一件事</b>：把 {@link #start(Context)} 里的占位跳转换成你的登录/首页路由。
 */
public final class FeatureHost {

    private static volatile StudyFacade facade;

    private FeatureHost() {
    }

    /** 由壳工程调用，只调一次。 */
    public static void install(StudyFacade impl) {
        facade = impl;
    }

    public static boolean installed() {
        return facade != null;
    }

    public static StudyFacade facade() {
        StudyFacade f = facade;
        if (f == null) {
            throw new ContractException(ContractException.INTERNAL,
                    "StudyFacade 未装配：检查 Cet4App 是否调用了 FeatureHost.install()");
        }
        return f;
    }

    /**
     * 应用入口路由。
     *
     * <p>TODO(老白)：按「有没有登录」分流——
     * <pre>
     * if (FeatureHost.facade().tryAutoLogin() != null) {
     *     context.startActivity(new Intent(context, HomeActivity.class));
     * } else {
     *     context.startActivity(new Intent(context, LoginActivity.class));
     * }
     * </pre>
     * 在页面没写之前，先跳 {@link PlaceholderActivity}，保证壳工程能装能跑。
     */
    public static void start(Context context) {
        Intent i = new Intent(context, PlaceholderActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context.startActivity(i);
    }
}
