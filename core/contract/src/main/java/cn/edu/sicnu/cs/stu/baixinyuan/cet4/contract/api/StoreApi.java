package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api;

import java.util.List;
import java.util.Map;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ErrorItem;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.FineSentence;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.JudgeResult;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenGroup;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenQuestion;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ProgressRecord;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ReadQuestion;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.StudyStats;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.SubmitOutcome;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.UserProfile;

/**
 * 业务与存储能力（老何实现）。
 * <p>账号、判分、积分、错题、进度、统计全部在这里落地，实现类由 :data:store 的
 * {@code StoreProvider} 提供。
 * <p>三条铁律：
 * <ol>
 *   <li>判分只比较选项标号，不比较选项正文。</li>
 *   <li>积分只在“首次答对”时加，重复答对为 0；答错不加不扣。</li>
 *   <li>一次提交内的所有写入（答题记录/积分流水/错题/进度/总分）必须在同一事务里，失败整体回滚。</li>
 * </ol>
 */
public interface StoreApi {

    // ---------------- 账号 ----------------

    /** 注册并返回新用户档案；账号已存在抛 {@code ContractException(USER_EXISTS)}。 */
    UserProfile register(String username, String password);

    /** 登录；账号不存在抛 USER_NOT_FOUND，密码错抛 WRONG_PASSWORD。 */
    UserProfile login(String username, String password);

    /** 读取档案；用户不存在抛 USER_NOT_FOUND。 */
    UserProfile profile(long userId);

    // ---------------- 提交判分 ----------------

    /** 阅读单题提交：判分 + 写记录 + 结算积分 + 错题收录，一个事务。 */
    JudgeResult submitRead(long userId, ReadQuestion question, String userAnswer);

    /**
     * 整体听力整组提交：answers 是 qId -> 选项标号，未作答的题不要放进 map。
     * 全部题目一次事务批量结算，要么全成功要么全失败。
     */
    SubmitOutcome submitListenBatch(long userId, ListenGroup group,
                                    List<ListenQuestion> questions, Map<String, String> answers);

    /**
     * 精听单句提交。
     *
     * @param question 该句配的题；过渡句不答题时传 null，此时只写入“已听”进度
     */
    JudgeResult submitFine(long userId, FineSentence sentence, ListenQuestion question,
                           String userAnswer);

    // ---------------- 错题 ----------------

    /** 错题列表；module 传 0 表示全部，按最近答错时间倒序。 */
    List<ErrorItem> errors(long userId, int module);

    /** 手动标记订正并移出错题本；题目不在错题本返回 false。 */
    boolean fixError(long userId, String qId);

    /** 清空该用户错题本。 */
    void clearErrors(long userId);

    // ---------------- 统计与进度 ----------------

    StudyStats stats(long userId);

    void saveProgress(long userId, String groupId, int module, int currentIndex, long playedMs);

    /** 无进度返回 null。 */
    ProgressRecord progress(long userId, String groupId);

    void clearProgress(long userId, String groupId);

    // ---------------- 维护 ----------------

    /** 重置学习数据：清空记录/流水/错题/进度并把总分归零，保留账号。 */
    void resetLearningData(long userId);
}
