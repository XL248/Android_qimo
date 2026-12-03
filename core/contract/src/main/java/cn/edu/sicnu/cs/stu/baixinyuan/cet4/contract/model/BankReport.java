package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 题库自检报告。老王改完 JSON 就看这里；ok=false 时 problems 逐条给出问题。 */
public final class BankReport {

    public final boolean ok;
    public final List<String> problems;
    public final String version;
    public final int readCount;
    public final int groupCount;
    public final int listenQuestionCount;
    public final int sentenceCount;
    public final int dictWordCount;

    public BankReport(boolean ok, List<String> problems, String version, int readCount,
                      int groupCount, int listenQuestionCount, int sentenceCount,
                      int dictWordCount) {
        this.ok = ok;
        this.problems = Collections.unmodifiableList(new ArrayList<>(problems));
        this.version = version;
        this.readCount = readCount;
        this.groupCount = groupCount;
        this.listenQuestionCount = listenQuestionCount;
        this.sentenceCount = sentenceCount;
        this.dictWordCount = dictWordCount;
    }

    public String summaryLine() {
        return "阅读 " + readCount + " 题 / 听力 " + groupCount + " 组 / 听力小题 "
                + listenQuestionCount + " / 精听句 " + sentenceCount + " / 词典 "
                + dictWordCount + " 词";
    }
}
