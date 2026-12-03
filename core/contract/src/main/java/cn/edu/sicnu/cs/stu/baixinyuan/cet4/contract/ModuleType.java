package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract;


/**
 * 题型编码。数据库、JSON、界面三处必须使用同一套数字。
 * <p>只允许在这里定义，禁止在各自模块里再写一份字面量。
 */
public final class ModuleType {

    public static final int READ = 1;
    public static final int LISTEN = 2;
    public static final int FINE = 3;

    private ModuleType() {
    }

    public static String nameOf(int module) {
        switch (module) {
            case READ:
                return "拆分阅读";
            case LISTEN:
                return "整体听力";
            case FINE:
                return "精听";
            default:
                return "未知题型";
        }
    }

    public static boolean isValid(int module) {
        return module == READ || module == LISTEN || module == FINE;
    }
}
