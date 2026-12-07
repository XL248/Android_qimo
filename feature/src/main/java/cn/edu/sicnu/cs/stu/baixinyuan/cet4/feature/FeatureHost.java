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
     * 应用入口路由：有会话进首页，没有就去登录（登录页内部还会再试一次自动登录）。
     */
    public static void start(Context context) {
        boolean logged = false;
        try {
            logged = facade() != null && facade().currentUserId() > 0;
        } catch (RuntimeException ignored) {
            // 装配失败时也走登录页，让页面把异常显示出来
        }
        Intent i = new Intent(context, logged ? HomeActivity.class : LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context.startActivity(i);
    }
}
