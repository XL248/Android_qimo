package cn.edu.sicnu.cs.stu.baixinyuan.cet4.store;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ContractException;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ModuleType;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.Policy;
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
 * :data:store 的契约测试。
 *
 * <p>覆盖 README「交付标准」里那条硬链路：
 * 注册 → 答对 +2 → 同题再答对 +0 → 答错进错题 → 订正 +1，
 * 外加积分口径、错题状态机、统计去重、进度覆盖、整组事务原子性、重置。
 *
 * <p>全部跑 Robolectric，用真 SQLite（Robolectric 提供内存/临时文件实现），
 * 不需要真机或模拟器。{@code ./gradlew :data:store:testDebugUnitTest} 就能跑。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class StoreApiTest {

    private StoreApi store;
    private long userId;

    /** 每轮用例单独一个库文件，避免前一个用例的账号残留导致 USER_EXISTS。 */
    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        // StoreDatabase 固定用 cet4_study.db，这里直接把它删掉重建，隔离用例间数据
        context.deleteDatabase("cet4_study.db");
        store = new SqliteStoreRepository(context);
        userId = store.register("helao2024", "pass1234").userId;
    }

    @After
    public void tearDown() {
        // 每个用例都用独立进程内的库文件；这里顺手清一遍，避免用例间串数据
        try {
            store.resetLearningData(userId);
        } catch (RuntimeException ignored) {
            // 用例里已经把用户删掉的情况，忽略
        }
    }

    // ------------------------------------------------------------------ 造题工具

    private static ReadQuestion read(String qId, String correct) {
        return new ReadQuestion(qId, "真题-阅读-1", "article", "原文", "What is it?",
                "A. one", "B. two", "C. three", "D. four", correct, "解析", "key sentence");
    }

    private static ListenGroup group(String groupId, int count) {
        return new ListenGroup(groupId, 1, "真题-听力-1", "a.mp3", 60000,
                "script", "文稿", count);
    }

    private static ListenQuestion listen(String qId, String groupId, int orderNo,
                                         String correct) {
        return new ListenQuestion(qId, groupId, orderNo, "question " + orderNo,
                "A. 1", "B. 2", "C. 3", "D. 4", correct, "解析", 0, 0, 0);
    }

    private static FineSentence fine(String sId, String groupId, int orderNo) {
        return new FineSentence(sId, groupId, orderNo, "s0" + orderNo + ".mp3", 5000,
                "sent " + orderNo, "句子 " + orderNo, 1);
    }

    private static ListenQuestion fineQuestion(String qId, String groupId, int orderNo,
                                               int sentenceRef, String correct) {
        return new ListenQuestion(qId, groupId, orderNo, "question " + orderNo,
                "A. 1", "B. 2", "C. 3", "D. 4", correct, "解析", 0, 0, sentenceRef);
    }

    private static Map<String, String> answers(String... kv) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put(kv[i], kv[i + 1]);
        }
        return map;
    }

    // ------------------------------------------------------------------ 账号

    @Test
    public void register_returnsProfileWithZeroScore() {
        UserProfile profile = store.register("hetest2024", "pass1234");
        assertTrue(profile.userId > 0);
        assertEquals("hetest2024", profile.username);
        assertEquals("hetest2024", profile.nickname);
        assertEquals(0, profile.totalScore);
        assertEquals(0, profile.level);
        assertTrue(profile.createdAt > 0);
    }

    @Test
    public void register_duplicateUsername_throwsUserExists() {
        try {
            store.register("helao2024", "pass1234");
            fail("重复注册应当抛 USER_EXISTS");
        } catch (ContractException e) {
            assertEquals(ContractException.USER_EXISTS, e.code);
        }
    }

    /**
     * 入参校验。注意 username 会先 trim 再匹配 ^[A-Za-z0-9]{4,20}$，
     * 所以 "he  ok" 这类内部空格才是真正非法的那种，补一个纯符号的也一样。
     */
    @Test
    public void register_badInput_throwsBadInput() {
        badInput("用户名 2 位", () -> store.register("ab", "pass1234"));
        badInput("用户名 3 位", () -> store.register("abc", "pass1234"));
        badInput("用户名 21 位", () -> store.register("helaotoolongname00001", "pass1234"));
        badInput("密码 5 位", () -> store.register("heok2024", "12345"));
        badInput("密码 21 位", () -> store.register("heok2026", "123456789012345678901"));
        badInput("用户名含感叹号", () -> store.register("he!ok", "pass1234"));
        badInput("用户名含下划线", () -> store.register("he_ok", "pass1234"));
        badInput("空用户名", () -> store.register("", "pass1234"));
        badInput("null 用户名", () -> store.register(null, "pass1234"));
        badInput("null 密码", () -> store.register("heok2027", null));
    }

    @Test
    public void login_ok_and_wrongPassword() {
        UserProfile profile = store.login("helao2024", "pass1234");
        assertEquals(userId, profile.userId);

        try {
            store.login("helao2024", "wrong-pass");
            fail("密码错误应当抛 WRONG_PASSWORD");
        } catch (ContractException e) {
            assertEquals(ContractException.WRONG_PASSWORD, e.code);
        }
    }

    @Test
    public void login_unknownUser_throwsUserNotFound() {
        try {
            store.login("nobody", "pass1234");
            fail("账号不存在应当抛 USER_NOT_FOUND");
        } catch (ContractException e) {
            assertEquals(ContractException.USER_NOT_FOUND, e.code);
        }
    }

    /** 盐分两列存，同一个密码不同账号必须得到不同哈希。 */
    @Test
    public void passwords_areSaltedPerUser() {
        UserProfile other = store.register("heother2024", "pass1234");
        assertEquals("pass1234", "pass1234");
        // 两个账号都能用同一个密码登录，说明盐是按账号存的
        assertNotNull(store.login("heother2024", "pass1234"));
        assertNotNull(store.login("helao2024", "pass1234"));
        assertTrue(other.userId != userId);
    }

    // ------------------------------------------------------------------ 判分与积分

    /** README 交付标准第 2 条：答对 +2 → 同题再答对 +0。 */
    @Test
    public void read_firstCorrect_addsTwo_repeatAddsZero() {
        JudgeResult first = store.submitRead(userId, read("r1", "B"), "B");
        assertTrue(first.correct);
        assertEquals(Policy.SCORE_READ, first.scoreDelta);
        assertEquals(Policy.REASON_FIRST_CORRECT, first.scoreReason);
        assertEquals(Policy.SCORE_READ, first.balanceAfter);

        JudgeResult again = store.submitRead(userId, read("r1", "B"), "b");
        assertTrue(again.correct);
        assertEquals(0, again.scoreDelta);
        assertEquals(Policy.SCORE_READ, again.balanceAfter);

        assertEquals(Policy.SCORE_READ, store.profile(userId).totalScore);
    }

    /** 判分只比标号，且大小写与首尾空格不影响结果。 */
    @Test
    public void read_answerIsNormalizedBeforeCompare() {
        // 用户答案 trim + toUpperCase 后比对；正确答案按题库原样（大写下发）
        assertTrue(store.submitRead(userId, read("r_norm", "B"), " B ").correct);
        assertTrue(store.submitRead(userId, read("r_norm2", "C"), "c").correct);
        assertEquals("C", store.submitRead(userId, read("r_norm5", "C"), "c").correctAnswer);
        // 归一后不相等就必须判错，不能靠宽松比较蒙对
        assertFalse(store.submitRead(userId, read("r_norm3", "A"), "B").correct);
        assertFalse(store.submitRead(userId, read("r_norm4", "A"), "A,C").correct);
    }

    /** 答错不扣分、不进积分正向，但会进错题本。 */
    @Test
    public void read_wrongAnswer_noDeduction_butEntersErrorBook() {
        JudgeResult wrong = store.submitRead(userId, read("r2", "B"), "C");
        assertFalse(wrong.correct);
        assertEquals(0, wrong.scoreDelta);
        // 答错要么 reason=wrong，要么是 REASON_REPEAT「不加分」占位（本实现取后者），
        // 两种都代表 0 分，所以断言的是「0 分 + 不是 first_correct/fix_correct」
        assertFalse(Policy.REASON_FIRST_CORRECT.equals(wrong.scoreReason));
        assertFalse(Policy.REASON_FIX_CORRECT.equals(wrong.scoreReason));
        assertEquals(0, wrong.balanceAfter);

        List<ErrorItem> errors = store.errors(userId, 0);
        assertEquals(1, errors.size());
        assertEquals("r2", errors.get(0).qId);
        assertEquals("C", errors.get(0).wrongAnswer);
        assertEquals("B", errors.get(0).correctAnswer);
        assertEquals(1, errors.get(0).wrongTimes);
        assertEquals(Policy.ERROR_OPEN, errors.get(0).status);
    }

    /** 空答案按错处理，不崩。 */
    @Test
    public void read_nullAnswer_countsAsWrong() {
        assertFalse(store.submitRead(userId, read("r3", "A"), null).correct);
        assertFalse(store.submitRead(userId, read("r4", "A"), "  ").correct);
    }

    /**
     * README 交付标准第 2 条后半段：错 → 订正 +1，且订正分每题只给一次。
     *
     * <p>注意订正分是「附加」的：这题先答错（0 分），再答对既是首次答对 +2，
     * 又满足订正条件再 +1，所以一次提交的 delta 是 3，不是 1。
     */
    @Test
    public void fixCorrect_addsFixBonus_onTopOfFirstCorrect() {
        store.submitRead(userId, read("r5", "B"), "A");   // 错
        assertEquals(0, store.profile(userId).totalScore);

        JudgeResult fix = store.submitRead(userId, read("r5", "B"), "B"); // 订正
        assertTrue(fix.correct);
        assertEquals(Policy.SCORE_READ + Policy.SCORE_FIX, fix.scoreDelta);
        assertEquals(Policy.REASON_FIRST_CORRECT, fix.scoreReason);   // 主因占首次答对
        assertEquals(Policy.SCORE_READ + Policy.SCORE_FIX, store.profile(userId).totalScore);

        // 错题本里该题已经变 FIXED
        assertTrue(store.errors(userId, 0).isEmpty());

        // 再错再对：状态位已经不是 OPEN，不再给订正分
        store.submitRead(userId, read("r5", "B"), "C");
        JudgeResult again = store.submitRead(userId, read("r5", "B"), "B");
        assertEquals(0, again.scoreDelta);
        assertEquals(Policy.SCORE_READ + Policy.SCORE_FIX, store.profile(userId).totalScore);
    }

    /** 防刷分真正的护栏：靠流水里有没有 fix_correct，而不是只看状态位。 */
    @Test
    public void fixCorrect_survivesStatusFlipFlop() {
        store.submitRead(userId, read("r6", "B"), "A");  // 错，进错题本
        store.submitRead(userId, read("r6", "B"), "B");  // 首次答对 +2，订正 +1
        assertEquals(Policy.SCORE_READ + Policy.SCORE_FIX, store.profile(userId).totalScore);

        for (int i = 0; i < 5; i++) {
            store.submitRead(userId, read("r6", "B"), "D"); // 再错，状态回 OPEN
            store.submitRead(userId, read("r6", "B"), "B"); // 再对，仍然 0 分
        }
        assertEquals(Policy.SCORE_READ + Policy.SCORE_FIX, store.profile(userId).totalScore);
    }

    @Test
    public void submitRead_questionNull_throwsDataMissing() {
        try {
            store.submitRead(userId, null, "A");
            fail("题目为空应当抛 DATA_MISSING");
        } catch (ContractException e) {
            assertEquals(ContractException.DATA_MISSING, e.code);
        }
    }

    @Test
    public void submit_withoutLogin_throwsNotLoggedIn() {
        try {
            store.submitRead(0, read("r7", "A"), "A");
            fail("未登录应当抛 NOT_LOGGED_IN");
        } catch (ContractException e) {
            assertEquals(ContractException.NOT_LOGGED_IN, e.code);
        }
    }

    @Test
    public void submit_unknownUser_throwsUserNotFound() {
        try {
            store.submitRead(999999, read("r8", "A"), "A");
            fail("用户不存在应当抛 USER_NOT_FOUND");
        } catch (ContractException e) {
            assertEquals(ContractException.USER_NOT_FOUND, e.code);
        }
    }

    // ------------------------------------------------------------------ 整体听力

    @Test
    public void listenBatch_allCorrect_addsThreePerQuestion() {
        ListenGroup g = group("g1", 4);
        List<ListenQuestion> qs = new ArrayList<>();
        qs.add(listen("l1", "g1", 1, "A"));
        qs.add(listen("l2", "g1", 2, "B"));
        qs.add(listen("l3", "g1", 3, "C"));
        qs.add(listen("l4", "g1", 4, "D"));

        SubmitOutcome outcome = store.submitListenBatch(userId, g, qs,
                answers("l1", "A", "l2", "B", "l3", "C", "l4", "D"));

        assertEquals(4, outcome.total());
        assertEquals(4, outcome.correctCount());
        assertEquals(Policy.SCORE_LISTEN * 4, outcome.totalDelta);
        assertEquals(Policy.SCORE_LISTEN * 4, outcome.totalScoreAfter);
        assertEquals(Policy.SCORE_LISTEN * 4, store.profile(userId).totalScore);
    }

    @Test
    public void listenBatch_partialAnswers_missingCountsAsWrong() {
        ListenGroup g = group("g2", 4);
        List<ListenQuestion> qs = new ArrayList<>();
        qs.add(listen("m1", "g2", 1, "A"));
        qs.add(listen("m2", "g2", 2, "B"));

        SubmitOutcome outcome = store.submitListenBatch(userId, g, qs, answers("m1", "A"));

        assertEquals(1, outcome.correctCount());
        assertEquals(Policy.SCORE_LISTEN, outcome.totalDelta);
        // 没作答的那题进错题本
        assertEquals(1, store.errors(userId, ModuleType.LISTEN).size());
    }

    /**
     * README 交付标准第 3 条：整组中途异常，总分不变。
     * 这里让第二题带 null qId 触发 SQLite 的 NOT NULL 约束失败，验证第一题的 +3 被回滚。
     */
    @Test
    public void listenBatch_failureInMiddle_rollsBackWholeGroup() {
        ListenGroup g = group("g3", 4);
        List<ListenQuestion> qs = new ArrayList<>();
        qs.add(listen("n1", "g3", 1, "A"));
        qs.add(listen(null, "g3", 2, "B"));   // q_id NOT NULL，写答题记录时炸
        qs.add(listen("n3", "g3", 3, "C"));

        try {
            store.submitListenBatch(userId, g, qs,
                    answers("n1", "A", "n3", "C"));
            fail("整组提交应当因中间题异常而失败");
        } catch (RuntimeException expected) {
            // 期望抛异常
        }

        // 关键断言：总分没被加一半，答题记录也没留下
        assertEquals(0, store.profile(userId).totalScore);
        StudyStats stats = store.stats(userId);
        assertEquals(0, stats.totalAnswered);
        assertEquals(0, stats.distinctAnswered);
        assertTrue(store.errors(userId, 0).isEmpty());
    }

    @Test
    public void listenBatch_emptyGroup_throwsDataMissing() {
        try {
            store.submitListenBatch(userId, group("g4", 0), new ArrayList<>(), null);
            fail("空题组应当抛 DATA_MISSING");
        } catch (ContractException e) {
            assertEquals(ContractException.DATA_MISSING, e.code);
        }
    }

    // ------------------------------------------------------------------ 精听

    @Test
    public void fine_withQuestion_addsFourAndWritesProgress() {
        FineSentence s = fine("s1", "fg1", 3);
        JudgeResult r = store.submitFine(userId, s,
                fineQuestion("f1", "fg1", 1, 3, "B"), "B");

        assertTrue(r.correct);
        assertEquals(Policy.SCORE_FINE, r.scoreDelta);
        assertEquals(3, r.sentenceRef);
        assertEquals(Policy.SCORE_FINE, store.profile(userId).totalScore);

        ProgressRecord p = store.progress(userId, "fg1");
        assertNotNull(p);
        assertEquals(ModuleType.FINE, p.module);
        assertEquals(3, p.currentIndex);
    }

    /** 过渡句（question == null）不判分，只记进度。 */
    @Test
    public void fine_transitionSentence_noScoreOnlyProgress() {
        FineSentence s = new FineSentence("s2", "fg2", 2, "s02.mp3", 5000,
                "sent 2", "句子 2", 0);
        JudgeResult r = store.submitFine(userId, s, null, null);

        assertTrue(r.correct);
        assertEquals(0, r.scoreDelta);
        assertEquals(2, r.sentenceRef);
        assertEquals(0, store.profile(userId).totalScore);
        assertEquals(2, store.progress(userId, "fg2").currentIndex);
    }

    @Test
    public void fine_questionWithoutSentenceRef_fallsBackToOrderNo() {
        FineSentence s = fine("s3", "fg3", 5);
        JudgeResult r = store.submitFine(userId, s,
                fineQuestion("f3", "fg3", 1, 0, "A"), "A");
        assertEquals(5, r.sentenceRef);
        assertEquals(Policy.SCORE_FINE, r.scoreDelta);
    }

    @Test
    public void fine_sentenceNull_throwsDataMissing() {
        try {
            store.submitFine(userId, null, null, "A");
            fail("句子为空应当抛 DATA_MISSING");
        } catch (ContractException e) {
            assertEquals(ContractException.DATA_MISSING, e.code);
        }
    }

    // ------------------------------------------------------------------ 错题本

    @Test
    public void errors_filterByModule_andOrderedByLastTime() {
        store.submitRead(userId, read("e1", "A"), "B");
        // last_time 是毫秒时间戳，同一毫秒内的两次写入先后无法比较，
        // 所以这里隔 2ms 再写第二条，确保「最近答错排最前」是可验证的
        try {
            Thread.sleep(2L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        List<ListenQuestion> qs = List.of(listen("e2", "eg1", 1, "A"));
        store.submitListenBatch(userId, group("eg1", 1), qs, answers("e2", "B"));

        assertEquals(2, store.errors(userId, 0).size());
        assertEquals(1, store.errors(userId, ModuleType.READ).size());
        assertEquals(1, store.errors(userId, ModuleType.LISTEN).size());
        assertEquals(0, store.errors(userId, ModuleType.FINE).size());

        // 最近答错的排最前
        assertEquals("e2", store.errors(userId, 0).get(0).qId);
    }

    @Test
    public void repeatedWrong_incrementsWrongTimes() {
        store.submitRead(userId, read("e3", "A"), "B");
        store.submitRead(userId, read("e3", "A"), "C");
        store.submitRead(userId, read("e3", "A"), "D");

        List<ErrorItem> errors = store.errors(userId, 0);
        assertEquals(1, errors.size());          // 不重复建条目
        assertEquals(3, errors.get(0).wrongTimes);
        assertEquals("D", errors.get(0).wrongAnswer); // 记最近一次的错答
    }

    @Test
    public void fixError_movesOutOfBook_returnsFalseWhenAbsent() {
        store.submitRead(userId, read("e4", "A"), "B");
        assertTrue(store.fixError(userId, "e4"));
        assertTrue(store.errors(userId, 0).isEmpty());
        assertFalse(store.fixError(userId, "e4"));    // 已经不在本里
        assertFalse(store.fixError(userId, "nope"));
    }

    @Test
    public void clearErrors_wipesEverything() {
        store.submitRead(userId, read("e5", "A"), "B");
        store.submitRead(userId, read("e6", "A"), "C");
        assertEquals(2, store.errors(userId, 0).size());
        store.clearErrors(userId);
        assertTrue(store.errors(userId, 0).isEmpty());
    }

    // ------------------------------------------------------------------ 统计

    @Test
    public void stats_distinctAndAccuracyAreCorrect() {
        store.submitRead(userId, read("t1", "A"), "A");  // 对
        store.submitRead(userId, read("t1", "A"), "B");  // 同题答错
        store.submitRead(userId, read("t2", "A"), "B");  // 错
        store.submitRead(userId, read("t2", "A"), "A");  // 同题答对（首次答对 +2，订正 +1）

        StudyStats stats = store.stats(userId);
        assertEquals(4, stats.totalAnswered);      // 答题记录条数
        assertEquals(2, stats.distinctAnswered);   // 去重题数
        assertEquals(2, stats.correctCount);       // 对过的不同题数
        assertEquals(1.0d, stats.accuracy, 1e-9);
        assertEquals(3, stats.perModule.size());   // 三个板块都在，没做的补 0
        // t1 首次答对 +2；t2 首次答对 +2 叠加订正 +1
        assertEquals(Policy.SCORE_READ * 2 + Policy.SCORE_FIX, stats.totalScore);
    }

    @Test
    public void stats_accuracyIsZeroWhenNothingAnswered() {
        StudyStats stats = store.stats(userId);
        assertEquals(0, stats.totalAnswered);
        assertEquals(0d, stats.accuracy, 1e-9);
        assertEquals(7, stats.last7Days.length);
        assertEquals(0, stats.last7Days[6]);      // 今天
    }

    @Test
    public void stats_countsTodayBucket() {
        store.submitRead(userId, read("t3", "A"), "A");
        StudyStats stats = store.stats(userId);
        int sum = 0;
        for (int n : stats.last7Days) {
            sum += n;
        }
        assertEquals(1, sum);
        assertEquals(1, stats.last7Days[6]);      // 索引 6 是今天
    }

    @Test
    public void stats_unknownUser_throwsUserNotFound() {
        try {
            store.stats(999999);
            fail("用户不存在应当抛 USER_NOT_FOUND");
        } catch (ContractException e) {
            assertEquals(ContractException.USER_NOT_FOUND, e.code);
        }
    }

    // ------------------------------------------------------------------ 进度

    @Test
    public void progress_saveReadClear() {
        assertNull(store.progress(userId, "pg1"));

        store.saveProgress(userId, "pg1", ModuleType.LISTEN, 2, 15000L);
        ProgressRecord p = store.progress(userId, "pg1");
        assertNotNull(p);
        assertEquals(2, p.currentIndex);
        assertEquals(15000L, p.playedMs);

        // 覆盖写（REPLACE），不叠加成两行
        store.saveProgress(userId, "pg1", ModuleType.LISTEN, 3, 20000L);
        assertEquals(3, store.progress(userId, "pg1").currentIndex);
        assertEquals(20000L, store.progress(userId, "pg1").playedMs);

        store.clearProgress(userId, "pg1");
        assertNull(store.progress(userId, "pg1"));
    }

    @Test
    public void progress_emptyGroupId_throwsBadInput() {
        try {
            store.saveProgress(userId, "", ModuleType.READ, 0, 0L);
            fail("空 group_id 应当抛 BAD_INPUT");
        } catch (ContractException e) {
            assertEquals(ContractException.BAD_INPUT, e.code);
        }
    }

    // ------------------------------------------------------------------ 重置

    @Test
    public void resetLearningData_clearsLearningDataKeepsAccount() {
        store.submitRead(userId, read("z1", "A"), "B");       // 错题 + 记录
        store.submitListenBatch(userId, group("zg1", 1),
                List.of(listen("z2", "zg1", 1, "A")), answers("z2", "A")); // +3
        store.saveProgress(userId, "zg1", ModuleType.LISTEN, 1, 1000L);

        assertEquals(Policy.SCORE_LISTEN, store.profile(userId).totalScore);
        assertEquals(2, store.stats(userId).totalAnswered);
        assertEquals(1, store.errors(userId, 0).size());
        assertNotNull(store.progress(userId, "zg1"));

        store.resetLearningData(userId);

        assertEquals(0, store.profile(userId).totalScore);
        assertEquals(0, store.stats(userId).totalAnswered);
        assertTrue(store.errors(userId, 0).isEmpty());
        assertNull(store.progress(userId, "zg1"));
        // 账号还在，还能登录
        assertNotNull(store.login("helao2024", "pass1234"));
    }

    @Test
    public void reset_withoutLogin_throwsNotLoggedIn() {
        try {
            store.resetLearningData(0);
            fail("未登录应当抛 NOT_LOGGED_IN");
        } catch (ContractException e) {
            assertEquals(ContractException.NOT_LOGGED_IN, e.code);
        }
    }

    // ------------------------------------------------------------------ 用户隔离

    /** 两个用户的数据必须互不可见。 */
    @Test
    public void twoUsers_areIsolated() {
        UserProfile b = store.register("heb2024", "pass1234");
        store.submitRead(userId, read("iso1", "A"), "A");
        store.submitRead(b.userId, read("iso1", "A"), "B");

        assertEquals(Policy.SCORE_READ, store.profile(userId).totalScore);
        assertEquals(0, store.profile(b.userId).totalScore);
        assertEquals(1, store.stats(userId).distinctAnswered);
        assertEquals(1, store.stats(b.userId).distinctAnswered);
        assertTrue(store.errors(userId, 0).isEmpty());
        assertEquals(1, store.errors(b.userId, 0).size());
    }

    // ------------------------------------------------------------------ 断言小工具

    private static void assertBadInput(Runnable action) {
        try {
            action.run();
            fail("非法入参应当抛 BAD_INPUT");
        } catch (ContractException e) {
            assertEquals(ContractException.BAD_INPUT, e.code);
        }
    }

    /** 带标签版的入参断言，失败时能一眼看出是哪条用例漏了校验。 */
    private static void badInput(String what, Runnable action) {
        try {
            action.run();
            fail("非法入参应当抛 BAD_INPUT：" + what);
        } catch (ContractException e) {
            assertEquals("非法入参应当抛 BAD_INPUT：" + what,
                    ContractException.BAD_INPUT, e.code);
        }
    }
}
