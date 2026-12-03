package cn.edu.sicnu.cs.stu.baixinyuan.android_qimo;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.bank.BankProvider;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ContractException;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.BankApi;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StoreApi;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StudyFacade;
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
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.store.StoreProvider;

/**
 * 装配层：把题库（老王的 BankApi）和业务存储（老何的 StoreApi）拼成前端要的 StudyFacade。
 *
 * <p>这里只做「编排」，不写业务规则：判分、积分、错题状态全在 StoreApi 里，题目内容全在 BankApi 里。
 * 装配层唯一的职责是补两件事：
 * <ol>
 *     <li>按 qId / groupId 把「前端给的一点点信息」补成后端需要的完整对象（取题、取句子）；</li>
 *     <li>记住当前登录用户，把 userId 透传给 StoreApi。</li>
 * </ol>
 *
 * <p>换实现只需要改 {@link Cet4App} 里 new 的那一行，前端与两个后端都不用动。
 */
public final class DefaultStudyFacade implements StudyFacade {

    private static final String PREFS = "cet4_session";
    private static final String KEY_UID = "uid";
    private static final String KEY_REMEMBER = "remember";
    private static final String KEY_NAME = "username";

    private final Context appContext;
    private final BankApi bank;
    private final StoreApi store;
    private final SharedPreferences prefs;

    private volatile long userId;
    private volatile UserProfile cached;

    public DefaultStudyFacade(Context context) {
        this.appContext = context.getApplicationContext();
        this.bank = BankProvider.get(appContext);
        this.store = StoreProvider.get(appContext);
        this.prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.userId = prefs.getLong(KEY_UID, 0L);
    }

    // ---------------- 登录态 ----------------

    @Override
    public long currentUserId() {
        return userId;
    }

    @Override
    public UserProfile currentUser() {
        if (userId <= 0) {
            return null;
        }
        if (cached == null) {
            cached = store.profile(userId);
        }
        return cached;
    }

    @Override
    public UserProfile register(String username, String password) {
        UserProfile p = store.register(username, password);
        bind(p, false);
        return p;
    }

    @Override
    public UserProfile login(String username, String password, boolean rememberMe) {
        UserProfile p = store.login(username, password);
        bind(p, rememberMe);
        return p;
    }

    @Override
    public void logout() {
        userId = 0L;
        cached = null;
        prefs.edit().clear().apply();
    }

    @Override
    public UserProfile tryAutoLogin() {
        if (userId <= 0 || !prefs.getBoolean(KEY_REMEMBER, false)) {
            return null;
        }
        try {
            UserProfile p = store.profile(userId);
            if (p == null) {
                logout();
                return null;
            }
            cached = p;
            return p;
        } catch (ContractException e) {
            logout();
            return null;
        }
    }

    private void bind(UserProfile p, boolean rememberMe) {
        cached = p;
        userId = p.userId;
        prefs.edit()
                .putLong(KEY_UID, p.userId)
                .putString(KEY_NAME, p.username)
                .putBoolean(KEY_REMEMBER, rememberMe)
                .apply();
        if (!rememberMe) {
            // 仍然记住本次会话，只是下次启动不再自动登录
            prefs.edit().putBoolean(KEY_REMEMBER, false).apply();
        }
    }

    private long requireUser() {
        long id = userId;
        if (id <= 0) {
            throw new ContractException(ContractException.NOT_LOGGED_IN, "尚未登录");
        }
        return id;
    }

    // ---------------- 题库透传 ----------------

    @Override
    public String bankVersion() {
        return bank.bankVersion();
    }

    @Override
    public List<ReadQuestion> readQuestions() {
        return bank.readQuestions();
    }

    @Override
    public ReadQuestion readQuestion(String qId) {
        return bank.readQuestion(qId);
    }

    @Override
    public List<ListenGroup> listenGroups(int type) {
        return bank.listenGroups(type);
    }

    @Override
    public ListenGroup listenGroup(String groupId) {
        return bank.listenGroup(groupId);
    }

    @Override
    public List<ListenQuestion> listenQuestions(String groupId) {
        return bank.listenQuestions(groupId);
    }

    @Override
    public List<FineSentence> fineSentences(String groupId) {
        return bank.fineSentences(groupId);
    }

    @Override
    public ListenQuestion fineQuestionOf(String groupId, int orderNo) {
        return bank.fineQuestionOf(groupId, orderNo);
    }

    @Override
    public DictEntry lookupWord(String rawWord) {
        return bank.lookupWord(rawWord);
    }

    @Override
    public BankReport bankReport() {
        return bank.validate();
    }

    // ---------------- 提交判分（装配：补全对象 + 透传 userId） ----------------

    @Override
    public JudgeResult submitRead(String qId, String answer) {
        long uid = requireUser();
        ReadQuestion q = bank.readQuestion(qId);
        if (q == null) {
            throw new ContractException(ContractException.DATA_MISSING, "找不到阅读题：" + qId);
        }
        JudgeResult r = store.submitRead(uid, q, answer);
        cached = null;
        return r;
    }

    @Override
    public SubmitOutcome submitListen(String groupId, Map<String, String> answers) {
        long uid = requireUser();
        ListenGroup group = bank.listenGroup(groupId);
        if (group == null) {
            throw new ContractException(ContractException.DATA_MISSING, "找不到听力题组：" + groupId);
        }
        List<ListenQuestion> questions = bank.listenQuestions(groupId);
        Map<String, String> safe = answers == null
                ? Collections.<String, String>emptyMap() : new HashMap<>(answers);
        SubmitOutcome out = store.submitListenBatch(uid, group, questions, safe);
        cached = null;
        return out;
    }

    @Override
    public JudgeResult submitFine(String groupId, int orderNo, String answer) {
        long uid = requireUser();
        FineSentence target = null;
        List<FineSentence> sentences = bank.fineSentences(groupId);
        if (sentences != null) {
            for (FineSentence s : sentences) {
                if (s.orderNo == orderNo) {
                    target = s;
                    break;
                }
            }
        }
        if (target == null) {
            throw new ContractException(ContractException.DATA_MISSING,
                    "找不到精听句子：" + groupId + " #" + orderNo);
        }
        ListenQuestion question = bank.fineQuestionOf(groupId, orderNo);
        JudgeResult r = store.submitFine(uid, target, question, answer);
        cached = null;
        return r;
    }

    // ---------------- 错题 / 统计 / 进度 ----------------

    @Override
    public List<ErrorItem> errors(int module) {
        return store.errors(requireUser(), module);
    }

    @Override
    public boolean fixError(String qId) {
        boolean ok = store.fixError(requireUser(), qId);
        cached = null;
        return ok;
    }

    @Override
    public void clearErrors() {
        store.clearErrors(requireUser());
    }

    @Override
    public StudyStats stats() {
        return store.stats(requireUser());
    }

    @Override
    public void saveProgress(String groupId, int module, int index, long playedMs) {
        long uid = userId;
        if (uid <= 0) {
            return; // 未登录时不记进度，不抛异常，避免打断页面
        }
        store.saveProgress(uid, groupId, module, index, playedMs);
    }

    @Override
    public ProgressRecord progress(String groupId) {
        long uid = userId;
        if (uid <= 0) {
            return null;
        }
        return store.progress(uid, groupId);
    }

    @Override
    public void clearProgress(String groupId) {
        long uid = userId;
        if (uid <= 0) {
            return;
        }
        store.clearProgress(uid, groupId);
    }

    @Override
    public void resetLearningData() {
        long uid = requireUser();
        store.resetLearningData(uid);
        cached = null;
    }

    // ---------------- 音频 ----------------

    @Override
    public boolean hasAudio(String relativePath) {
        if (relativePath == null || relativePath.isEmpty()) {
            return false;
        }
        List<String> all = bank.audioRelativePaths();
        return all != null && all.contains(relativePath);
    }

    @Override
    public String audioAssetPath(String relativePath) {
        // 题目里的 audioPath 已经是相对 assets 的路径，前端直接交给 AudioAssets 落盘即可
        if (!hasAudio(relativePath)) {
            return null;
        }
        return relativePath;
    }

    /** 供调试页/自检用：把题库清单里的音频路径原样返回。 */
    public List<String> allAudioPaths() {
        List<String> all = bank.audioRelativePaths();
        return all == null ? new ArrayList<String>() : all;
    }
}
