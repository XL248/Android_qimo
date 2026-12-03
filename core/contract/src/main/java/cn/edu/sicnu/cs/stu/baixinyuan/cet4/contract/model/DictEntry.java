package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


/** 词典条目：点词释义浮层要显示的四项。 */
public final class DictEntry {

    public final String word;
    public final String phonetic;
    public final String pos;
    public final String meaning;

    public DictEntry(String word, String phonetic, String pos, String meaning) {
        this.word = word;
        this.phonetic = phonetic;
        this.pos = pos;
        this.meaning = meaning;
    }
}
