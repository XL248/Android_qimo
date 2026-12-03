package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 统计口径：总做题数=答题记录条数；有效题数=去重题数；正确率=正确记录数/有效题数。 */
public final class StudyStats {

    public final int totalAnswered;
    public final int distinctAnswered;
    public final int correctCount;
    public final double accuracy;
    public final List<ModuleStat> perModule;
    /** 近七日做题数，索引 0 是六天前，索引 6 是今天。 */
    public final int[] last7Days;
    public final int totalScore;
    public final String levelName;

    public StudyStats(int totalAnswered, int distinctAnswered, int correctCount, double accuracy,
                      List<ModuleStat> perModule, int[] last7Days,
                      int totalScore, String levelName) {
        this.totalAnswered = totalAnswered;
        this.distinctAnswered = distinctAnswered;
        this.correctCount = correctCount;
        this.accuracy = accuracy;
        this.perModule = Collections.unmodifiableList(new ArrayList<>(perModule));
        this.last7Days = last7Days == null ? new int[7] : last7Days;
        this.totalScore = totalScore;
        this.levelName = levelName;
    }

    public String accuracyText() {
        return String.format(java.util.Locale.US, "%.1f%%", accuracy * 100);
    }
}
