package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


/** 进度：只记题号与播放位置，绝不含未提交的选项。 */
public final class ProgressRecord {

    public final long userId;
    public final String groupId;
    public final int module;
    public final int currentIndex;
    public final long playedMs;
    public final long savedAt;

    public ProgressRecord(long userId, String groupId, int module, int currentIndex,
                          long playedMs, long savedAt) {
        this.userId = userId;
        this.groupId = groupId;
        this.module = module;
        this.currentIndex = currentIndex;
        this.playedMs = playedMs;
        this.savedAt = savedAt;
    }
}
