package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


import java.util.LinkedHashMap;
import java.util.Map;

/** 拆分阅读题：一段 30~80 词短文 + 一道单选。字段与设计文档 tb_read_question 一一对应。 */
public final class ReadQuestion {

    public final String qId;
    public final String source;
    public final String articleEn;
    public final String articleCn;
    public final String questionEn;
    public final String optionA;
    public final String optionB;
    public final String optionC;
    public final String optionD;
    public final String correctAns;
    public final String analysis;
    public final String keySentence;

    public ReadQuestion(String qId, String source, String articleEn, String articleCn,
                        String questionEn, String optionA, String optionB, String optionC,
                        String optionD, String correctAns, String analysis, String keySentence) {
        this.qId = qId;
        this.source = source;
        this.articleEn = articleEn;
        this.articleCn = articleCn;
        this.questionEn = questionEn;
        this.optionA = optionA;
        this.optionB = optionB;
        this.optionC = optionC;
        this.optionD = optionD;
        this.correctAns = correctAns;
        this.analysis = analysis;
        this.keySentence = keySentence;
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
}
