package cn.edu.sicnu.cs.stu.baixinyuan.cet4.store;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ContractException;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StoreApi;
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
 * 业务与存储模块的空实现（骨架）。
 *
 * <p><b>这个文件是老何的起点，不是最终实现。</b> 读接口全部返回空，写接口统一抛
 * {@link ContractException#INTERNAL}——前端已经统一捕获并提示，所以不会崩。
 *
 * <p>怎么做：
 * <ol>
 *     <li>{@link StoreDatabase} 里已经建好五张表，可以直接用；要改表就在那里改并升版本号；</li>
 *     <li>新建 {@code SqliteStoreRepository implements StoreApi}，按 {@code docs/DB_SCHEMA.md}
 *         的规则把下面的 TODO 实现掉；</li>
 *     <li>把 {@link StoreProvider} 里 new 的类换成新实现，删掉本文件。</li>
 * </ol>
 *
 * <p>约束：{@link StoreApi} 的签名不许改；积分/等级数值只能引用
 * {@code contract.Policy} 里的常量，不许在本地再写一份魔法数字。
 */
final class StubStoreRepository implements StoreApi {

    StubStoreRepository(Context context) {
        // 将来的实现可以在这里 hold 一个 StoreDatabase，但不要在构造函数里灌数据
    }

    private static ContractException todo(String what) {
        return new ContractException(ContractException.INTERNAL, "存储模块待实现：" + what);
    }

    /** TODO(老何)：校验用户名 4~20 位且只含字母数字，密码 6~20 位，然后加盐哈希入库。 */
    @Override
    public UserProfile register(String username, String password) {
        throw todo("注册");
    }

    /** TODO(老何)：查用户 → 校验密码 → 返回 UserProfile（含 totalScore / level）。 */
    @Override
    public UserProfile login(String username, String password) {
        throw todo("登录");
    }

    /** TODO(老何)：按 userId 取用户，用于自动登录与刷新积分。 */
    @Override
    public UserProfile profile(long userId) {
        throw todo("读取用户资料");
    }

    /**
     * TODO(老何)：阅读单题结算。判分只比选项标号；按 Policy 决定 +2 / +1 / 0；
     * 写答题记录、积分流水、错题记录；整个过程一个事务。
     */
    @Override
    public JudgeResult submitRead(long userId, ReadQuestion question, String userAnswer) {
        throw todo("阅读判分");
    }

    /**
     * TODO(老何)：整组听力一次性结算。4 题要么全落库要么全回滚，
     * 最后返回 SubmitOutcome（总分变化 + 最新总分 + 等级名）。
     */
    @Override
    public SubmitOutcome submitListenBatch(long userId, ListenGroup group,
                                           List<ListenQuestion> questions,
                                           Map<String, String> answers) {
        throw todo("整体听力判分");
    }

    /**
     * TODO(老何)：精听单句结算 +4；question 为 null 表示这句只是「听过」，
     * 只记进度不判分。
     */
    @Override
    public JudgeResult submitFine(long userId, FineSentence sentence,
                                  ListenQuestion question, String userAnswer) {
        throw todo("精听判分");
    }

    /** TODO(老何)：module=0 全部，1/2/3 按模块筛；按 last_time 倒序。 */
    @Override
    public List<ErrorItem> errors(long userId, int module) {
        return new ArrayList<>();
    }

    /** TODO(老何)：把错题标记为已订正；顺手把该用户积分缓存失效。 */
    @Override
    public boolean fixError(long userId, String qId) {
        throw todo("错题订正");
    }

    /** TODO(老何)：清空错题本（不含答题记录）。 */
    @Override
    public void clearErrors(long userId) {
        throw todo("清空错题");
    }

    /** TODO(老何)：统计总答题数、去重题数、正确数、正确率、分模块统计。 */
    @Override
    public StudyStats stats(long userId) {
        throw todo("学习统计");
    }

    /**
     * TODO(老何)：保存进度。用 insertWithOnConflict(CONFLICT_REPLACE)，
     * 别用 UPSERT（Android 7 的 SQLite 3.9 不认）。
     */
    @Override
    public void saveProgress(long userId, String groupId, int module,
                             int currentIndex, long playedMs) {
        throw todo("保存进度");
    }

    /** TODO(老何)：取进度，没有返回 null。 */
    @Override
    public ProgressRecord progress(long userId, String groupId) {
        return null;
    }

    /** TODO(老何)：删掉某组进度。 */
    @Override
    public void clearProgress(long userId, String groupId) {
        throw todo("清除进度");
    }

    /** TODO(老何)：只清该用户的学习数据（答题、积分、错题、进度），账号保留。 */
    @Override
    public void resetLearningData(long userId) {
        throw todo("重置学习数据");
    }
}
