package cn.edu.sicnu.cs.stu.baixinyuan.cet4.bank;

import android.content.Context;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.BankApi;

/**
 * :data:bank 对外唯一的入口。壳工程装配时只调这一个方法。
 * <p>老王改动题库内容或解析逻辑，只要保持 {@link BankApi} 不变，其它模块零改动。
 */
public final class BankProvider {

    private static volatile BankApi instance;

    private BankProvider() {
    }

    public static BankApi get(Context context) {
        if (instance == null) {
            synchronized (BankProvider.class) {
                if (instance == null) {
                    // 题库已接入，走 assets 实现；StubBankRepository 保留作对照，不再使用。
                    instance = new AssetBankRepository(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    /** 仅供自检与单元测试使用：重置单例，强制重新解析 assets。 */
    public static void reset() {
        instance = null;
    }
}