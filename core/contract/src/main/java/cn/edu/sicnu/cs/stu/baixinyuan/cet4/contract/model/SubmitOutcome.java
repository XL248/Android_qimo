package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 一次提交的完整结果：逐题判分 + 本次总加分 + 结算后总分。 */
public final class SubmitOutcome {

    public final String groupId;
    public final List<JudgeResult> results;
    public final int totalDelta;
    public final int totalScoreAfter;
    public final String levelName;

    public SubmitOutcome(String groupId, List<JudgeResult> results, int totalDelta,
                         int totalScoreAfter, String levelName) {
        this.groupId = groupId;
        this.results = Collections.unmodifiableList(new ArrayList<>(results));
        this.totalDelta = totalDelta;
        this.totalScoreAfter = totalScoreAfter;
        this.levelName = levelName;
    }

    public int correctCount() {
        int n = 0;
        for (JudgeResult r : results) {
            if (r.correct) {
                n++;
            }
        }
        return n;
    }

    public int total() {
        return results.size();
    }

    public JudgeResult resultOf(String qId) {
        for (JudgeResult r : results) {
            if (r.qId.equals(qId)) {
                return r;
            }
        }
        return null;
    }
}
