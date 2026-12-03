package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 听力小题。整体听力用它出题（audioStartMs/audioEndMs 标注答案区间），
 * 精听也用它出题（sentenceRef 标注答案对应第几句）。
 */
public final class ListenQuestion {

    public final String qId;
    public final String groupId;
    public final int orderNo;
    public final String questionEn;
    public final String optionA;
    public final String optionB;
    public final String optionC;
    public final String optionD;
    public final String correctAns;
    public final String analysis;
    public final int audioStartMs;
    public final int audioEndMs;
    /** 精听中答案对应的句子序号，从 1 开始；0 表示该题不属于精听。 */
    public final int sentenceRef;

    public ListenQuestion(String qId, String groupId, int orderNo, String questionEn,
                          String optionA, String optionB, String optionC, String optionD,
                          String correctAns, String analysis,
                          int audioStartMs, int audioEndMs, int sentenceRef) {
        this.qId = qId;
        this.groupId = groupId;
        this.orderNo = orderNo;
        this.questionEn = questionEn;
        this.optionA = optionA;
        this.optionB = optionB;
        this.optionC = optionC;
        this.optionD = optionD;
        this.correctAns = correctAns;
        this.analysis = analysis;
        this.audioStartMs = audioStartMs;
        this.audioEndMs = audioEndMs;
        this.sentenceRef = sentenceRef;
    }

    public String optionOf(String letter) {
        if (letter == null) {
            return null;
        }
        switch (letter.trim().toUpperCase()) {
            case "A":
                return optionA;
            case "B":
                return optionB;
            case "C":
                return optionC;
            case "D":
                return optionD;
            default:
                return null;
        }
    }

    public Map<String, String> options() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("A", optionA);
        map.put("B", optionB);
        map.put("C", optionC);
        map.put("D", optionD);
        return map;
    }

    /** 答案区间文本，如 "01:12—01:18"；区间无效时返回空串。 */
    public String rangeText() {
        if (audioEndMs <= 0) {
            return "";
        }
        return mmss(audioStartMs) + "—" + mmss(audioEndMs);
    }

    private static String mmss(int ms) {
        int total = Math.max(0, ms) / 1000;
        return String.format(java.util.Locale.US, "%02d:%02d", total / 60, total % 60);
    }
}
