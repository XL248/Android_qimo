package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


/** 分题型完成量。 */
public final class ModuleStat {

    public final int module;
    public final String name;
    public final int distinctAnswered;
    public final int correctCount;

    public ModuleStat(int module, String name, int distinctAnswered, int correctCount) {
        this.module = module;
        this.name = name;
        this.distinctAnswered = distinctAnswered;
        this.correctCount = correctCount;
    }

    public int accuracyPercent() {
        return distinctAnswered == 0 ? 0 : correctCount * 100 / distinctAnswered;
    }
}
