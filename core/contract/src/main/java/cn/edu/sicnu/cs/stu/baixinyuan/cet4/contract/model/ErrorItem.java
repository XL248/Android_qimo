package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


/** 错题本条目。题干与出处是快照，题库替换后列表仍可读。 */
public final class ErrorItem {

    public final long id;
    public final long userId;
    public final String qId;
    public final int module;
    public final String groupId;
    public final String questionStem;
    public final String source;
    public final String wrongAnswer;
    public final String correctAnswer;
    public final int wrongTimes;
    /** 0 未订正，1 已订正。 */
    public final int status;
    public final long lastTime;

    public ErrorItem(long id, long userId, String qId, int module, String groupId,
                     String questionStem, String source, String wrongAnswer,
                     String correctAnswer, int wrongTimes, int status, long lastTime) {
        this.id = id;
        this.userId = userId;
        this.qId = qId;
        this.module = module;
        this.groupId = groupId;
        this.questionStem = questionStem;
        this.source = source;
        this.wrongAnswer = wrongAnswer;
        this.correctAnswer = correctAnswer;
        this.wrongTimes = wrongTimes;
        this.status = status;
        this.lastTime = lastTime;
    }

    public boolean fixed() {
        return status == 1;
    }
}
