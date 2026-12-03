package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api;

import java.util.List;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.BankReport;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.DictEntry;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.FineSentence;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenGroup;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenQuestion;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ReadQuestion;

/**
 * 题库数据能力（老王实现）。
 * <p>只读、同步、无网络。实现类由 :data:bank 的 {@code BankProvider} 提供。
 * <p>边界约定：
 * <ul>
 *   <li>只返回契约模型，不返回自己的内部实体。</li>
 *   <li>查询不到时返回 null 或空集合，不抛异常；数据本身损坏由 {@link #validate()} 报告。</li>
 *   <li>词典查询必须自己做词形还原（去掉 -s/-es/-ed/-ing），前端传原始词元。</li>
 * </ul>
 */
public interface BankApi {

    /** 题库版本号。题库内容改动时递增，前端可用于判断是否要清理缓存。 */
    String bankVersion();

    /** 全部拆分阅读题，按题号升序。 */
    List<ReadQuestion> readQuestions();

    /** 单道阅读题；不存在返回 null。 */
    ReadQuestion readQuestion(String qId);

    /**
     * 听力题组。
     *
     * @param type 0 表示全部；1 新闻，2 长对话，3 篇章
     * @return 按题组编号升序的列表，可能为空
     */
    List<ListenGroup> listenGroups(int type);

    /** 单个题组；不存在返回 null。 */
    ListenGroup listenGroup(String groupId);

    /** 某题组下的小题，按 order_no 升序。 */
    List<ListenQuestion> listenQuestions(String groupId);

    /** 某题组下的精听句子，按 order_no 升序。 */
    List<FineSentence> fineSentences(String groupId);

    /**
     * 精听：取某句配的题。
     *
     * @param orderNo 句子序号，从 1 开始
     * @return 该句没有配题时返回 null
     */
    ListenQuestion fineQuestionOf(String groupId, int orderNo);

    /**
     * 点词查义。
     *
     * @param rawWord 原文词元，可带大小写、可带屈折变化
     * @return 未收录返回 null（前端提示“词库暂未收录该词”）
     */
    DictEntry lookupWord(String rawWord);

    /** assets 中全部音频的相对路径，供首次启动解压与界面侧校验使用。 */
    List<String> audioRelativePaths();

    /** 自检：序号连续性、音频是否存在、题目引用是否越界。给老王自己用，也给联调用。 */
    BankReport validate();
}
