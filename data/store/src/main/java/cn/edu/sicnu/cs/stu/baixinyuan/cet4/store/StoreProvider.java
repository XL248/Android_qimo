package cn.edu.sicnu.cs.stu.baixinyuan.cet4.store;

import android.content.Context;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StoreApi;

/**
 * :data:store 对外唯一入口。壳工程装配时只调这一个方法。
 * <p>老何改动判分、积分、错题、进度、统计与表结构，只要保持 {@link StoreApi} 不变，
 * 前端与题库模块零改动。
 */
public final class StoreProvider {

    private static volatile StoreApi instance;

    private StoreProvider() {
    }

    public static StoreApi get(Context context) {
        if (instance == null) {
            synchronized (StoreProvider.class) {
                if (instance == null) {
                    instance = new SqliteStoreRepository(context.getApplicationContext());
                }
            }
        }
        return instance;
    }
}
