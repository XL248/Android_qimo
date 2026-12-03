package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api;

import java.util.List;
import java.util.Map;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.BankReport;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.DictEntry;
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
 * 前端唯一依赖的门面。界面只认识它，完全不需要知道题库模块与存储模块的存在。
 * <p>实现（{@code DefaultStudyFacade}）放在 :app，是整个工程里唯一的装配点：
 * 它把 {@link BankApi} 与 {@link StoreApi} 拼起来，补上“从题库取正确答案再交给
 * 存储判分”的编排逻辑，并持有登录态。
 * <p>因此：老白只依赖本接口就能编译和运行（配一份实现即可）；老王的改动只影响题库内容；
 * 老何的改动只影响判分与落库。任何人都不需要改别人的模块。
 */
public interface StudyFacade {

    // ---------------- 登录态 ----------------

    /** 当前登录用户 id；未登录返回 -1。 */
    long currentUserId();

    /** 当前登录用户档案；未登录返回 null。 */
    UserProfile currentUser();

    /** 注册成功即自动登录。 */
    UserProfile register(String username, String password);

    /** 登录成功后按 rememberMe 决定是否写入“记住我”。 */
    UserProfile login(String username, String password, boolean rememberMe);

    /** 退出登录：清除记住我，保留历史数据。 */
    void logout();

    /** 启动时尝试自动登录；成功返回档案，否则 null。 */
    UserProfile tryAutoLogin();

    // ---------------- 题库 ----------------

    String bankVersion();

    List<ReadQuestion> readQuestions();

    ReadQuestion readQuestion(String qId);

    List<ListenGroup> listenGroups(int type);

    ListenGroup listenGroup(String groupId);

    List<ListenQuestion> listenQuestions(String groupId);

    List<FineSentence> fineSentences(String groupId);

    ListenQuestion fineQuestionOf(String groupId, int orderNo);

    DictEntry lookupWord(String rawWord);

    BankReport bankReport();

    // ---------------- 提交 ----------------

    JudgeResult submitRead(String qId, String answer);

    SubmitOutcome submitListen(String groupId, Map<String, String> answers);

    JudgeResult submitFine(String groupId, int orderNo, String answer);

    // ---------------- 错题 / 统计 / 进度 ----------------

    List<ErrorItem> errors(int module);

    boolean fixError(String qId);

    void clearErrors();

    StudyStats stats();

    void saveProgress(String groupId, int module, int index, long playedMs);

    ProgressRecord progress(String groupId);

    void clearProgress(String groupId);

    /** 重置当前用户的学习数据。 */
    void resetLearningData();

    // ---------------- 音频 ----------------

    /** 音频是否随包内置（用于缺失提示）。 */
    boolean hasAudio(String relativePath);

    /** 音频在 assets 中的相对路径；不存在返回 null。 */
    String audioAssetPath(String relativePath);
}
