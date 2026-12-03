package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


/** 精听句子。对应 tb_fine_sentence；order_no 是解析定位的唯一依据。 */
public final class FineSentence {

    public final String sId;
    public final String groupId;
    /** 句子序号，从 1 开始，与文件名 s01.mp3 的数字一致。 */
    public final int orderNo;
    public final String audioPath;
    public final int durationMs;
    public final String enText;
    public final String cnText;
    /** 1 表示该句配题，0 表示过渡句（只播放、只给翻译和点词）。 */
    public final int hasQuestion;

    public FineSentence(String sId, String groupId, int orderNo, String audioPath,
                        int durationMs, String enText, String cnText, int hasQuestion) {
        this.sId = sId;
        this.groupId = groupId;
        this.orderNo = orderNo;
        this.audioPath = audioPath;
        this.durationMs = durationMs;
        this.enText = enText;
        this.cnText = cnText;
        this.hasQuestion = hasQuestion;
    }

    public boolean hasQuestion() {
        return hasQuestion == 1;
    }
}
