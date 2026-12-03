package cn.edu.sicnu.cs.stu.baixinyuan.cet4.bank;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.BankApi;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.BankReport;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.DictEntry;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.FineSentence;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenGroup;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenQuestion;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ReadQuestion;

/**
 * 题库模块的空实现（骨架）。
 *
 * <p><b>这个文件是老王的起点，不是最终实现。</b> 它让项目在题库还没做的时候也能整体编译、
 * 装机、跑起来（列表为空，界面显示空态），从而保证「三个人各写各的」这件事成立。
 *
 * <p>怎么做：
 * <ol>
 *     <li>在 {@code src/main/assets/} 按 {@code docs/BANK_JSON_CONTRACT.md} 放题库与音频；</li>
 *     <li>新建 {@code AssetBankRepository implements BankApi}，把下面的 TODO 逐条实现；</li>
 *     <li>把 {@link BankProvider} 里 new 的类换成新实现，删掉本文件。</li>
 * </ol>
 *
 * <p>约束：{@link BankApi} 的签名不许改。
 */
final class StubBankRepository implements BankApi {

    StubBankRepository(Context context) {
        // 将来的实现可以在这里读 assets 版本号、建索引，但不要在主线程解析大 JSON
    }

    @Override
    public String bankVersion() {
        return "0.0-stub";
    }

    /**
     * TODO(老王)：扫描 assets/bank_manifest.json 的 read_files，解析成 ReadQuestion 列表。
     * 返回空列表时前端显示「题库准备中」，不会崩。
     */
    @Override
    public List<ReadQuestion> readQuestions() {
        return new ArrayList<>();
    }

    /** TODO(老王)：按 qId 从已解析的阅读题里查；查不到返回 null。 */
    @Override
    public ReadQuestion readQuestion(String qId) {
        return null;
    }

    /**
     * TODO(老王)：扫描 group_files。type=0 返回全部，1 只要长对话，2 只要短文听写。
     */
    @Override
    public List<ListenGroup> listenGroups(int type) {
        return new ArrayList<>();
    }

    /** TODO(老王)：按 groupId 查题组；查不到返回 null。 */
    @Override
    public ListenGroup listenGroup(String groupId) {
        return null;
    }

    /** TODO(老王)：返回该组的整体听力题（questions 数组），按 order_no 升序。 */
    @Override
    public List<ListenQuestion> listenQuestions(String groupId) {
        return new ArrayList<>();
    }

    /** TODO(老王)：返回该组的逐句精听素材（sentences 数组），按 order_no 升序。 */
    @Override
    public List<FineSentence> fineSentences(String groupId) {
        return new ArrayList<>();
    }

    /**
     * TODO(老王)：取第 orderNo 句配的精听题。
     * <p>注意：精听题必须用独立 qId（如 {@code XXX_f1}），否则和整体听力共用一条
     * 答题记录，先做听力再练精听会永远加不到分。
     */
    @Override
    public ListenQuestion fineQuestionOf(String groupId, int orderNo) {
        return null;
    }

    /** TODO(老王)：按首字母分片加载词典，并支持 -s/-es/-ies/-ed/-ing 还原。 */
    @Override
    public DictEntry lookupWord(String rawWord) {
        return null;
    }

    /**
     * TODO(老王)：把 bank_manifest.json 里 audio_files 全列出来。
     * 前端用这个白名单判断「这段音频到底存不存在」。
     */
    @Override
    public List<String> audioRelativePaths() {
        return Collections.emptyList();
    }

    /**
     * TODO(老王)：校验题库完整性——选项非空、correct_ans ∈ A~D、序号连续、
     * sentence_ref 不越界、音频文件真实存在、词典分片名和首字母一致。
     */
    @Override
    public BankReport validate() {
        List<String> problems = new ArrayList<>();
        problems.add("题库尚未接入：请在 data/bank/src/main/assets 下按契约放置数据");
        return new BankReport(false, problems, bankVersion(), 0, 0, 0, 0, 0);
    }
}
