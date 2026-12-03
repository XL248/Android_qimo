package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


/** 单题的判分结果，前端据此高亮选项、展开解析、决定按钮文案。 */
public final class JudgeResult {

    public final String qId;
    public final int module;
    public final String userAnswer;
    public final boolean correct;
    public final String correctAnswer;
    public final String analysis;
    /** 阅读题：答案对应的原文句；听力题：可为空。 */
    public final String keySentence;
    public final int audioStartMs;
    public final int audioEndMs;
    /** 精听：答案对应第几句；0 表示不适用。 */
    public final int sentenceRef;
    /** 本次实际加分（重复作答为 0）。 */
    public final int scoreDelta;
    /** 加分原因，见 Policy.REASON_*。 */
    public final String scoreReason;
    /** 结算后的总积分。 */
    public final int balanceAfter;

    public JudgeResult(String qId, int module, String userAnswer, boolean correct,
                       String correctAnswer, String analysis, String keySentence,
                       int audioStartMs, int audioEndMs, int sentenceRef,
                       int scoreDelta, String scoreReason, int balanceAfter) {
        this.qId = qId;
        this.module = module;
        this.userAnswer = userAnswer;
        this.correct = correct;
        this.correctAnswer = correctAnswer;
        this.analysis = analysis;
        this.keySentence = keySentence;
        this.audioStartMs = audioStartMs;
        this.audioEndMs = audioEndMs;
        this.sentenceRef = sentenceRef;
        this.scoreDelta = scoreDelta;
        this.scoreReason = scoreReason;
        this.balanceAfter = balanceAfter;
    }

    /** 精听解析第一行固定使用的文案。 */
    public String sentenceRefLine() {
        return sentenceRef > 0 ? "答案对应第 " + sentenceRef + " 句音频" : "";
    }
}
