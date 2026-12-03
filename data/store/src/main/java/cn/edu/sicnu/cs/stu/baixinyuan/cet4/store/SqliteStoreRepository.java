package cn.edu.sicnu.cs.stu.baixinyuan.cet4.store;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ContractException;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ModuleType;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.Policy;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StoreApi;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ErrorItem;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.FineSentence;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.JudgeResult;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenGroup;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenQuestion;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ModuleStat;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ProgressRecord;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ReadQuestion;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.StudyStats;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.SubmitOutcome;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.UserProfile;

/**
 * {@link StoreApi} 的 SQLite 实现：账号、判分、积分、错题、进度、统计。
 *
 * <p>三条铁律的落地方式：
 * <ol>
 *   <li>判分只比选项标号，{@link #sameAnswer} 统一 trim + 转大写；</li>
 *   <li>积分只在“首次答对”时加，重复答对写一条 0 分流水；订正加分每题只给一次
 *       （靠 {@code score_record.reason = fix_correct} 去重，防止反复答错答对刷分）；</li>
 *   <li>每次提交（含整组听力）都包在一个事务里，任何一步抛异常整体回滚。</li>
 * </ol>
 *
 * <p>表结构见 {@link StoreDatabase} 与 {@code docs/DB_SCHEMA.md}。
 * 所有方法都是同步阻塞调用，调用方负责放到工作线程。
 */
final class SqliteStoreRepository implements StoreApi {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9]{4,20}$");
    private static final int PASSWORD_MIN = 6;
    private static final int PASSWORD_MAX = 20;

    private static final String TABLE_USER = "tb_user";
    private static final String TABLE_ANSWER = "tb_answer_record";
    private static final String TABLE_SCORE = "tb_score_record";
    private static final String TABLE_ERROR = "tb_error_record";
    private static final String TABLE_PROGRESS = "tb_progress";

    private final StoreDatabase database;

    SqliteStoreRepository(Context context) {
        this.database = new StoreDatabase(context.getApplicationContext());
    }

    // ------------------------------------------------------------------ 账号

    @Override
    public UserProfile register(String username, String password) {
        String name = username == null ? "" : username.trim();
        String pwd = password == null ? "" : password;
        if (!USERNAME_PATTERN.matcher(name).matches()) {
            throw new ContractException(ContractException.BAD_INPUT, "用户名需为 4~20 位字母或数字");
        }
        if (pwd.length() < PASSWORD_MIN || pwd.length() > PASSWORD_MAX) {
            throw new ContractException(ContractException.BAD_INPUT, "密码需为 6~20 位");
        }

        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            if (userRowOf(db, name) != null) {
                throw new ContractException(ContractException.USER_EXISTS, "该用户名已被注册");
            }
            String salt = PasswordHasher.newSalt();
            ContentValues values = new ContentValues();
            values.put("username", name);
            values.put("password_hash", PasswordHasher.hash(pwd, salt));
            values.put("salt", salt);
            values.put("nickname", name);
            values.put("total_score", 0);
            values.put("level", Policy.levelCode(0));
            values.put("created_at", System.currentTimeMillis());
            long userId = db.insertOrThrow(TABLE_USER, null, values);
            db.setTransactionSuccessful();
            return profileOf(db, userId);
        } finally {
            db.endTransaction();
        }
    }

    @Override
    public UserProfile login(String username, String password) {
        String name = username == null ? "" : username.trim();
        String pwd = password == null ? "" : password;
        if (name.isEmpty() || pwd.isEmpty()) {
            throw new ContractException(ContractException.BAD_INPUT, "用户名和密码不能为空");
        }

        SQLiteDatabase db = database.getWritableDatabase();
        Row row = userRowOf(db, name);
        if (row == null) {
            throw new ContractException(ContractException.USER_NOT_FOUND, "账号不存在");
        }
        if (!PasswordHasher.matches(pwd, row.salt, row.passwordHash)) {
            throw new ContractException(ContractException.WRONG_PASSWORD, "密码错误");
        }
        return toProfile(row);
    }

    @Override
    public UserProfile profile(long userId) {
        SQLiteDatabase db = database.getReadableDatabase();
        Row row = userRowOf(db, userId);
        if (row == null) {
            throw new ContractException(ContractException.USER_NOT_FOUND, "用户不存在");
        }
        return toProfile(row);
    }

    // ------------------------------------------------------------------ 提交判分

    @Override
    public JudgeResult submitRead(long userId, ReadQuestion question, String userAnswer) {
        if (question == null) {
            throw new ContractException(ContractException.DATA_MISSING, "题目不存在");
        }
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            requireUser(db, userId);
            JudgeResult result = settle(db, userId, question.qId, ModuleType.READ, null,
                    question.correctAns, userAnswer, question.analysis, question.keySentence,
                    0, 0, 0, question.questionEn, question.source);
            db.setTransactionSuccessful();
            return result;
        } finally {
            db.endTransaction();
        }
    }

    @Override
    public SubmitOutcome submitListenBatch(long userId, ListenGroup group,
                                           List<ListenQuestion> questions,
                                           Map<String, String> answers) {
        if (group == null || questions == null || questions.isEmpty()) {
            throw new ContractException(ContractException.DATA_MISSING, "听力题组为空");
        }
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            requireUser(db, userId);
            List<JudgeResult> results = new ArrayList<>(questions.size());
            int totalDelta = 0;
            int balanceAfter = 0;
            for (ListenQuestion q : questions) {
                String answer = answers == null ? null : answers.get(q.qId);
                JudgeResult one = settle(db, userId, q.qId, ModuleType.LISTEN, group.groupId,
                        q.correctAns, answer, q.analysis, null,
                        q.audioStartMs, q.audioEndMs, q.sentenceRef, q.questionEn, group.source);
                results.add(one);
                totalDelta += one.scoreDelta;
                balanceAfter = one.balanceAfter;
            }
            db.setTransactionSuccessful();
            return new SubmitOutcome(group.groupId, results, totalDelta, balanceAfter,
                    Policy.levelName(balanceAfter));
        } finally {
            db.endTransaction();
        }
    }

    @Override
    public JudgeResult submitFine(long userId, FineSentence sentence, ListenQuestion question,
                                  String userAnswer) {
        if (sentence == null) {
            throw new ContractException(ContractException.DATA_MISSING, "精听句子不存在");
        }
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            requireUser(db, userId);
            JudgeResult result;
            if (question == null) {
                // 过渡句：不判分，只把“听到第几句”写进进度
                writeProgress(db, userId, sentence.groupId, ModuleType.FINE, sentence.orderNo, 0);
                result = new JudgeResult(sentence.sId, ModuleType.FINE, "", true,
                        "", "本句为过渡句，只需听懂与查看翻译，不计分。", null,
                        0, 0, sentence.orderNo, 0, nilReason(), scoreOfUser(db, userId));
            } else {
                int ref = question.sentenceRef > 0 ? question.sentenceRef : sentence.orderNo;
                result = settle(db, userId, question.qId, ModuleType.FINE, sentence.groupId,
                        question.correctAns, userAnswer, question.analysis, sentence.enText,
                        question.audioStartMs, question.audioEndMs, ref,
                        question.questionEn, null);
                writeProgress(db, userId, sentence.groupId, ModuleType.FINE, sentence.orderNo, 0);
            }
            db.setTransactionSuccessful();
            return result;
        } finally {
            db.endTransaction();
        }
    }

    // ------------------------------------------------------------------ 错题

    @Override
    public List<ErrorItem> errors(long userId, int module) {
        SQLiteDatabase db = database.getReadableDatabase();
        StringBuilder sql = new StringBuilder(
                "SELECT id, user_id, q_id, module, group_id, question_stem, source,"
                        + " wrong_answer, correct_answer, wrong_times, status, last_time"
                        + " FROM " + TABLE_ERROR + " WHERE user_id = ? AND status = ?");
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(userId));
        args.add(String.valueOf(Policy.ERROR_OPEN));
        if (module != 0) {
            sql.append(" AND module = ?");
            args.add(String.valueOf(module));
        }
        sql.append(" ORDER BY last_time DESC");

        List<ErrorItem> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                list.add(new ErrorItem(
                        c.getLong(0), c.getLong(1), c.getString(2), c.getInt(3),
                        c.getString(4),
                        c.isNull(5) ? "" : c.getString(5),
                        c.isNull(6) ? "" : c.getString(6),
                        c.getString(7), c.getString(8), c.getInt(9), c.getInt(10), c.getLong(11)));
            }
        }
        return list;
    }

    @Override
    public boolean fixError(long userId, String qId) {
        SQLiteDatabase db = database.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("status", Policy.ERROR_FIXED);
        int rows = db.update(TABLE_ERROR, values, "user_id = ? AND q_id = ? AND status = ?",
                new String[]{String.valueOf(userId), qId, String.valueOf(Policy.ERROR_OPEN)});
        return rows > 0;
    }

    @Override
    public void clearErrors(long userId) {
        database.getWritableDatabase()
                .delete(TABLE_ERROR, "user_id = ?", new String[]{String.valueOf(userId)});
    }

    // ------------------------------------------------------------------ 统计与进度

    @Override
    public StudyStats stats(long userId) {
        SQLiteDatabase db = database.getReadableDatabase();
        Row user = userRowOf(db, userId);
        if (user == null) {
            throw new ContractException(ContractException.USER_NOT_FOUND, "用户不存在");
        }

        int totalAnswered = queryInt(db,
                "SELECT COUNT(*) FROM " + TABLE_ANSWER + " WHERE user_id = ?", userId);
        int distinctAnswered = queryInt(db,
                "SELECT COUNT(DISTINCT q_id) FROM " + TABLE_ANSWER + " WHERE user_id = ?", userId);
        int correctCount = queryInt(db,
                "SELECT COUNT(DISTINCT q_id) FROM " + TABLE_ANSWER
                        + " WHERE user_id = ? AND is_correct = 1", userId);
        double accuracy = distinctAnswered == 0 ? 0d : (double) correctCount / distinctAnswered;

        List<ModuleStat> perModule = new ArrayList<>(3);
        int[] modules = {ModuleType.READ, ModuleType.LISTEN, ModuleType.FINE};
        for (int module : modules) {
            int distinct = queryInt(db,
                    "SELECT COUNT(DISTINCT q_id) FROM " + TABLE_ANSWER
                            + " WHERE user_id = ? AND module = ?", userId, module);
            int correct = queryInt(db,
                    "SELECT COUNT(DISTINCT q_id) FROM " + TABLE_ANSWER
                            + " WHERE user_id = ? AND module = ? AND is_correct = 1",
                    userId, module);
            perModule.add(new ModuleStat(module, ModuleType.nameOf(module), distinct, correct));
        }

        StudyStats stats = new StudyStats(totalAnswered, distinctAnswered, correctCount, accuracy,
                perModule, last7Days(db, userId), user.totalScore,
                Policy.levelName(user.totalScore));
        return stats;
    }

    /**
     * 近七日做题数：以“本地零点”为界分桶，索引 6 是今天。
     * 不用 UTC，否则早八点的记录会被算到昨天。
     */
    private int[] last7Days(SQLiteDatabase db, long userId) {
        int[] buckets = new int[7];
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        long todayStart = calendar.getTimeInMillis();
        long weekStart = todayStart - 6L * 24 * 60 * 60 * 1000;

        try (Cursor c = db.rawQuery(
                "SELECT answered_at FROM " + TABLE_ANSWER
                        + " WHERE user_id = ? AND answered_at >= ?",
                new String[]{String.valueOf(userId), String.valueOf(weekStart)})) {
            while (c.moveToNext()) {
                long t = c.getLong(0);
                long offset = t - weekStart;
                int index = (int) (offset / (24L * 60 * 60 * 1000));
                if (index >= 0 && index < 7) {
                    buckets[index]++;
                }
            }
        }
        return buckets;
    }

    @Override
    public void saveProgress(long userId, String groupId, int module, int currentIndex,
                             long playedMs) {
        if (groupId == null || groupId.isEmpty()) {
            throw new ContractException(ContractException.BAD_INPUT, "group_id 不能为空");
        }
        SQLiteDatabase db = database.getWritableDatabase();
        requireUser(db, userId);
        writeProgress(db, userId, groupId, module, currentIndex, playedMs);
    }

    /** 进度表写法固定走 REPLACE：Android 7 的 SQLite 3.9 不认 UPSERT。 */
    private void writeProgress(SQLiteDatabase db, long userId, String groupId, int module,
                               int currentIndex, long playedMs) {
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("group_id", groupId);
        values.put("module", module);
        values.put("current_index", currentIndex);
        values.put("played_ms", playedMs);
        values.put("saved_at", System.currentTimeMillis());
        db.insertWithOnConflict(TABLE_PROGRESS, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    @Override
    public ProgressRecord progress(long userId, String groupId) {
        SQLiteDatabase db = database.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT user_id, group_id, module, current_index, played_ms, saved_at"
                        + " FROM " + TABLE_PROGRESS + " WHERE user_id = ? AND group_id = ? LIMIT 1",
                new String[]{String.valueOf(userId), groupId})) {
            if (!c.moveToFirst()) {
                return null;
            }
            return new ProgressRecord(c.getLong(0), c.getString(1), c.getInt(2),
                    c.getInt(3), c.getLong(4), c.getLong(5));
        }
    }

    @Override
    public void clearProgress(long userId, String groupId) {
        database.getWritableDatabase().delete(TABLE_PROGRESS, "user_id = ? AND group_id = ?",
                new String[]{String.valueOf(userId), groupId});
    }

    // ------------------------------------------------------------------ 维护

    @Override
    public void resetLearningData(long userId) {
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            requireUser(db, userId);
            String[] args = {String.valueOf(userId)};
            db.delete(TABLE_ANSWER, "user_id = ?", args);
            db.delete(TABLE_SCORE, "user_id = ?", args);
            db.delete(TABLE_ERROR, "user_id = ?", args);
            db.delete(TABLE_PROGRESS, "user_id = ?", args);

            ContentValues values = new ContentValues();
            values.put("total_score", 0);
            values.put("level", Policy.levelCode(0));
            db.update(TABLE_USER, values, "user_id = ?", args);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // ------------------------------------------------------------------ 结算核心

    /**
     * 单题结算，调用方必须已经处于事务中。
     * 依次做：判分 → 写答题记录 → 结算积分与流水 → 更新总分 → 错题增改。
     */
    private JudgeResult settle(SQLiteDatabase db, long userId, String qId, int module,
                               String groupId, String correctAns, String userAnswer,
                               String analysis, String keySentence,
                               int audioStartMs, int audioEndMs, int sentenceRef,
                               String questionStem, String source) {
        String answer = normalize(userAnswer);
        boolean correct = !answer.isEmpty() && sameAnswer(correctAns, answer);
        String standard = normalize(correctAns);

        int balance = scoreOfUser(db, userId);
        int delta = 0;
        String reason = nilReason();

        if (correct) {
            boolean firstCorrect = queryInt(db,
                    "SELECT COUNT(*) FROM " + TABLE_ANSWER
                            + " WHERE user_id = ? AND q_id = ? AND is_correct = 1",
                    userId, qId) == 0;
            if (firstCorrect) {
                int gain = Policy.scoreOf(module);
                if (gain > 0) {
                    balance += gain;
                    delta += gain;
                    reason = Policy.REASON_FIRST_CORRECT;
                    insertScore(db, userId, module, qId, gain, Policy.REASON_FIRST_CORRECT, balance);
                }
            } else {
                insertScore(db, userId, module, qId, 0, Policy.REASON_REPEAT, balance);
            }

            // 错题订正：该题在错题本里且从未给过订正分，才 +1（每题只给一次，防刷分）
            if (isOpenError(db, userId, qId) && !hasFixScore(db, userId, qId)) {
                balance += Policy.SCORE_FIX;
                delta += Policy.SCORE_FIX;
                if (Policy.REASON_REPEAT.equals(reason)) {
                    // 只有「重复答对」是占位 reason 时才顶替成订正；
                    // 首次答对（first_correct）必须保留，否则 +2 与 +1 叠在一笔里对不上账
                    reason = Policy.REASON_FIX_CORRECT;
                }
                insertScore(db, userId, module, qId, Policy.SCORE_FIX,
                        Policy.REASON_FIX_CORRECT, balance);
            }
            markErrorFixed(db, userId, qId);
        } else {
            insertScore(db, userId, module, qId, 0, Policy.REASON_WRONG, balance);
            upsertError(db, userId, qId, module, groupId, questionStem, source,
                    answer, standard);
        }

        insertAnswer(db, userId, qId, module, groupId, answer, correct);
        if (delta > 0 || correct) {
            updateUserScore(db, userId, balance);
        }

        return new JudgeResult(qId, module, answer, correct, standard, analysis, keySentence,
                audioStartMs, audioEndMs, sentenceRef, delta, reason, balance);
    }

    private void insertAnswer(SQLiteDatabase db, long userId, String qId, int module,
                              String groupId, String userAnswer, boolean correct) {
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("q_id", qId);
        values.put("module", module);
        values.put("group_id", groupId);
        values.put("user_answer", userAnswer);
        values.put("is_correct", correct ? 1 : 0);
        values.put("answered_at", System.currentTimeMillis());
        db.insert(TABLE_ANSWER, null, values);
    }

    private void insertScore(SQLiteDatabase db, long userId, int module, String qId,
                             int delta, String reason, int balanceAfter) {
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("module", module);
        values.put("q_id", qId);
        values.put("delta", delta);
        values.put("reason", reason);
        values.put("balance_after", balanceAfter);
        values.put("created_at", System.currentTimeMillis());
        db.insert(TABLE_SCORE, null, values);
    }

    private void upsertError(SQLiteDatabase db, long userId, String qId, int module,
                             String groupId, String questionStem, String source,
                             String wrongAnswer, String correctAnswer) {
        int times = queryInt(db,
                "SELECT wrong_times FROM " + TABLE_ERROR + " WHERE user_id = ? AND q_id = ?",
                userId, qId);
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("q_id", qId);
        values.put("module", module);
        values.put("group_id", groupId);
        values.put("question_stem", questionStem);
        values.put("source", source);
        values.put("wrong_answer", wrongAnswer);
        values.put("correct_answer", correctAnswer);
        values.put("wrong_times", times + 1);
        values.put("status", Policy.ERROR_OPEN);
        values.put("last_time", System.currentTimeMillis());
        db.insertWithOnConflict(TABLE_ERROR, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private void markErrorFixed(SQLiteDatabase db, long userId, String qId) {
        ContentValues values = new ContentValues();
        values.put("status", Policy.ERROR_FIXED);
        db.update(TABLE_ERROR, values, "user_id = ? AND q_id = ? AND status = ?",
                new String[]{String.valueOf(userId), qId, String.valueOf(Policy.ERROR_OPEN)});
    }

    private boolean isOpenError(SQLiteDatabase db, long userId, String qId) {
        return queryInt(db, "SELECT COUNT(*) FROM " + TABLE_ERROR
                + " WHERE user_id = ? AND q_id = ? AND status = ?",
                userId, qId, Policy.ERROR_OPEN) > 0;
    }

    private boolean hasFixScore(SQLiteDatabase db, long userId, String qId) {
        return queryInt(db, "SELECT COUNT(*) FROM " + TABLE_SCORE
                + " WHERE user_id = ? AND q_id = ? AND reason = ?",
                userId, qId, Policy.REASON_FIX_CORRECT) > 0;
    }

    private int scoreOfUser(SQLiteDatabase db, long userId) {
        Row row = userRowOf(db, userId);
        return row == null ? 0 : row.totalScore;
    }

    private void updateUserScore(SQLiteDatabase db, long userId, int score) {
        ContentValues values = new ContentValues();
        values.put("total_score", score);
        values.put("level", Policy.levelCode(score));
        db.update(TABLE_USER, values, "user_id = ?", new String[]{String.valueOf(userId)});
    }

    // ------------------------------------------------------------------ 查询辅助

    private void requireUser(SQLiteDatabase db, long userId) {
        if (userId <= 0) {
            throw new ContractException(ContractException.NOT_LOGGED_IN, "未登录");
        }
        if (queryInt(db, "SELECT COUNT(*) FROM " + TABLE_USER + " WHERE user_id = ?", userId) == 0) {
            throw new ContractException(ContractException.USER_NOT_FOUND, "用户不存在");
        }
    }

    /** 变参取单个整数：第一个参数之后的都当作 where 的字符串参数；无行返回 0。 */
    private int queryInt(SQLiteDatabase db, String sql, Object... args) {
        String[] selection;
        if (args == null) {
            selection = null;
        } else {
            selection = new String[args.length];
            for (int i = 0; i < args.length; i++) {
                selection[i] = String.valueOf(args[i]);
            }
        }
        try (Cursor c = db.rawQuery(sql, selection)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private Row userRowOf(SQLiteDatabase db, String username) {
        return queryUser(db, "username = ?", new String[]{username});
    }

    private Row userRowOf(SQLiteDatabase db, long userId) {
        return queryUser(db, "user_id = ?", new String[]{String.valueOf(userId)});
    }

    private Row queryUser(SQLiteDatabase db, String where, String[] args) {
        try (Cursor c = db.rawQuery(
                "SELECT user_id, username, nickname, password_hash, salt, total_score, created_at"
                        + " FROM " + TABLE_USER + " WHERE " + where + " LIMIT 1", args)) {
            if (!c.moveToFirst()) {
                return null;
            }
            Row row = new Row();
            row.userId = c.getLong(0);
            row.username = c.getString(1);
            row.nickname = c.getString(2);
            row.passwordHash = c.getString(3);
            row.salt = c.getString(4);
            row.totalScore = c.getInt(5);
            row.createdAt = c.getLong(6);
            return row;
        }
    }

    private UserProfile profileOf(SQLiteDatabase db, long userId) {
        Row row = userRowOf(db, userId);
        if (row == null) {
            throw new ContractException(ContractException.USER_NOT_FOUND, "用户不存在");
        }
        return toProfile(row);
    }

    private UserProfile toProfile(Row row) {
        return new UserProfile(row.userId, row.username, row.nickname, row.totalScore,
                Policy.levelCode(row.totalScore), Policy.levelName(row.totalScore),
                row.createdAt);
    }

    // ------------------------------------------------------------------ 小工具

    private static String normalize(String letter) {
        return letter == null ? "" : letter.trim().toUpperCase();
    }

    private static boolean sameAnswer(String correct, String user) {
        return !correct.isEmpty() && correct.equals(user);
    }

    /** 不加分时的 reason 占位，前端不读它。 */
    private static String nilReason() {
        return Policy.REASON_REPEAT;
    }

    /** tb_user 一行的内存快照，避免在多处重复 moveToXxx。 */
    private static final class Row {
        long userId;
        String username;
        String nickname;
        String passwordHash;
        String salt;
        int totalScore;
        long createdAt;
    }
}