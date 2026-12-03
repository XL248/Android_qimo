package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract;


/**
 * 全局规则常量：积分分值、等级阈值、提交结果的原因标签。
 * <p>前端展示、后端结算都读这里，避免两边各写一个数导致对不上。
 */
public final class Policy {

    /** 拆分阅读首次答对加分。 */
    public static final int SCORE_READ = 2;
    /** 整体听力首次答对加分。 */
    public static final int SCORE_LISTEN = 3;
    /** 精听首次答对加分。 */
    public static final int SCORE_FINE = 4;
    /** 错题订正答对加分，每题一次。 */
    public static final int SCORE_FIX = 1;

    /** 等级阈值：0~50 新手，51~200 稳步备考，201 以上冲刺阶段。 */
    public static final int LEVEL_MID = 51;
    public static final int LEVEL_HIGH = 201;

    /** 积分流水原因标签，写入 tb_score_record.reason。 */
    public static final String REASON_FIRST_CORRECT = "first_correct";
    public static final String REASON_FIX_CORRECT = "fix_correct";
    public static final String REASON_WRONG = "wrong";
    public static final String REASON_REPEAT = "repeat_correct";

    /** 错题状态。 */
    public static final int ERROR_OPEN = 0;
    public static final int ERROR_FIXED = 1;

    private Policy() {
    }

    public static int scoreOf(int module) {
        switch (module) {
            case ModuleType.READ:
                return SCORE_READ;
            case ModuleType.LISTEN:
                return SCORE_LISTEN;
            case ModuleType.FINE:
                return SCORE_FINE;
            default:
                return 0;
        }
    }

    public static int levelCode(int totalScore) {
        if (totalScore >= LEVEL_HIGH) {
            return 2;
        }
        if (totalScore >= LEVEL_MID) {
            return 1;
        }
        return 0;
    }

    public static String levelName(int totalScore) {
        switch (levelCode(totalScore)) {
            case 2:
                return "冲刺阶段";
            case 1:
                return "稳步备考";
            default:
                return "新手";
        }
    }
}
