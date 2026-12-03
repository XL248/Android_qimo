package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


/** 听力题组（整体听力与精听共用同一份数据）。对应 tb_listen_group。 */
public final class ListenGroup {

    /** 1 新闻，2 长对话，3 篇章。 */
    public final int type;
    public final String groupId;
    public final String source;
    public final String audioPath;
    public final int durationMs;
    public final String scriptEn;
    public final String scriptCn;
    public final int sentenceCount;

    public ListenGroup(String groupId, int type, String source, String audioPath,
                       int durationMs, String scriptEn, String scriptCn, int sentenceCount) {
        this.groupId = groupId;
        this.type = type;
        this.source = source;
        this.audioPath = audioPath;
        this.durationMs = durationMs;
        this.scriptEn = scriptEn;
        this.scriptCn = scriptCn;
        this.sentenceCount = sentenceCount;
    }

    public String typeName() {
        switch (type) {
            case 1:
                return "新闻";
            case 2:
                return "长对话";
            case 3:
                return "篇章";
            default:
                return "听力";
        }
    }

    public boolean fineSupported() {
        return sentenceCount > 0;
    }
}
