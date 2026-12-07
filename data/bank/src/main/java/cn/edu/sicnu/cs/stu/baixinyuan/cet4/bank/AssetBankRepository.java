package cn.edu.sicnu.cs.stu.baixinyuan.cet4.bank;

import android.content.Context;
import android.content.res.AssetManager;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.BankApi;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.BankReport;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.DictEntry;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.FineSentence;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenGroup;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenQuestion;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ReadQuestion;

/**
 * 基于 assets 的题库实现，数据格式见 {@code docs/BANK_JSON_CONTRACT.md}。
 *
 * <p>三条原则：
 * <ul>
 *   <li>只读、同步、无网络，不抛异常——查不到就返回 null 或空集合，数据本身的问题交给 {@link #validate()}；</li>
 *   <li>懒加载 + 缓存：构造时只读 {@code bank_manifest.json}（几百字节），题组、阅读、词典都等第一次用到才解析；</li>
 *   <li>词典按首字母分片，检索时做词形还原，命中后按大小写形式返回原词。</li>
 * </ul>
 */
public final class AssetBankRepository implements BankApi {

    private static final String TAG = "AssetBankRepository";
    private static final String MANIFEST = "bank_manifest.json";
    /** 词典同时缓存的字母分片数，够覆盖一整句的词汇量。 */
    private static final int DICT_CACHE_SHARDS = 8;

    private final AssetManager assets;

    private String version = "0.0";
    private List<String> readFiles = new ArrayList<>();
    private List<String> groupFiles = new ArrayList<>();
    private List<String> dictShards = new ArrayList<>();
    private List<String> audioFiles = new ArrayList<>();

    private List<ReadQuestion> readCache;
    private final Map<String, ListenGroup> groupCache = new HashMap<>();
    private final Map<String, List<ListenQuestion>> questionCache = new HashMap<>();
    private final Map<String, List<FineSentence>> sentenceCache = new HashMap<>();
    private final Map<String, JSONObject> dictCache =
            new LinkedHashMap<String, JSONObject>(DICT_CACHE_SHARDS, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, JSONObject> eldest) {
                    return size() > DICT_CACHE_SHARDS;
                }
            };

    public AssetBankRepository(Context context) {
        this.assets = context.getApplicationContext().getAssets();
        loadManifest();
    }

    // ---------------------------------------------------------------- manifest

    private void loadManifest() {
        try {
            JSONObject root = new JSONObject(readText(MANIFEST));
            version = root.optString("version", "0.0");
            readFiles = toStringList(root.optJSONArray("read_files"));
            groupFiles = toStringList(root.optJSONArray("group_files"));
            dictShards = toStringList(root.optJSONArray("dict_shards"));
            audioFiles = toStringList(root.optJSONArray("audio_files"));
        } catch (JSONException | IOException e) {
            Log.w(TAG, "bank_manifest.json 读取失败，题库按空处理", e);
            readFiles = new ArrayList<>();
            groupFiles = new ArrayList<>();
            dictShards = new ArrayList<>();
            audioFiles = new ArrayList<>();
        }
    }

    private static List<String> toStringList(JSONArray array) {
        List<String> list = new ArrayList<>();
        if (array == null) {
            return list;
        }
        for (int i = 0; i < array.length(); i++) {
            String s = array.optString(i, "");
            if (!s.isEmpty()) {
                list.add(s);
            }
        }
        return list;
    }

    // ---------------------------------------------------------------- 阅读

    @Override
    public List<ReadQuestion> readQuestions() {
        if (readCache == null) {
            List<ReadQuestion> all = new ArrayList<>();
            for (String file : readFiles) {
                try {
                    JSONArray arr = new JSONArray(readText(file));
                    for (int i = 0; i < arr.length(); i++) {
                        ReadQuestion q = parseRead(arr.getJSONObject(i));
                        if (q != null) {
                            all.add(q);
                        }
                    }
                } catch (JSONException | IOException e) {
                    Log.w(TAG, "阅读题解析失败：" + file, e);
                }
            }
            Collections.sort(all, new Comparator<ReadQuestion>() {
                @Override
                public int compare(ReadQuestion a, ReadQuestion b) {
                    return a.qId.compareTo(b.qId);
                }
            });
            readCache = all;
        }
        return Collections.unmodifiableList(readCache);
    }

    @Override
    public ReadQuestion readQuestion(String qId) {
        if (qId == null) {
            return null;
        }
        for (ReadQuestion q : readQuestions()) {
            if (qId.equals(q.qId)) {
                return q;
            }
        }
        return null;
    }

    private static ReadQuestion parseRead(JSONObject o) {
        String qId = o.optString("q_id", "");
        if (qId.isEmpty()) {
            return null;
        }
        return new ReadQuestion(
                qId,
                o.optString("source", ""),
                o.optString("article_en", ""),
                o.optString("article_cn", ""),
                o.optString("question_en", ""),
                o.optString("option_a", ""),
                o.optString("option_b", ""),
                o.optString("option_c", ""),
                o.optString("option_d", ""),
                o.optString("correct_ans", "").trim().toUpperCase(Locale.US),
                o.optString("analysis", ""),
                o.optString("key_sentence", ""));
    }

    // ---------------------------------------------------------------- 听力题组

    @Override
    public List<ListenGroup> listenGroups(int type) {
        List<ListenGroup> all = new ArrayList<>();
        for (String file : groupFiles) {
            ListenGroup g = loadGroup(file);
            if (g != null && (type == 0 || g.type == type)) {
                all.add(g);
            }
        }
        Collections.sort(all, new Comparator<ListenGroup>() {
            @Override
            public int compare(ListenGroup a, ListenGroup b) {
                return a.groupId.compareTo(b.groupId);
            }
        });
        return Collections.unmodifiableList(all);
    }

    @Override
    public ListenGroup listenGroup(String groupId) {
        return groupId == null ? null : loadGroup(groupFileOf(groupId));
    }

    @Override
    public List<ListenQuestion> listenQuestions(String groupId) {
        List<ListenQuestion> all = questionsOf(groupId);
        List<ListenQuestion> full = new ArrayList<>();
        for (ListenQuestion q : all) {
            // sentence_ref > 0 的是精听题，只能在精听页出现，不能混进整体听力
            if (q.sentenceRef == 0) {
                full.add(q);
            }
        }
        return Collections.unmodifiableList(full);
    }

    @Override
    public List<FineSentence> fineSentences(String groupId) {
        if (groupId == null) {
            return Collections.emptyList();
        }
        if (!sentenceCache.containsKey(groupId)) {
            List<FineSentence> list = new ArrayList<>();
            JSONObject root = readGroupJson(groupId);
            JSONArray arr = root == null ? null : root.optJSONArray("sentences");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) {
                        continue;
                    }
                    int no = o.optInt("order_no", 0);
                    if (no <= 0) {
                        continue;
                    }
                    list.add(new FineSentence(
                            groupId + "_S" + no,
                            groupId,
                            no,
                            o.optString("audio_path", ""),
                            o.optInt("duration_ms", 0),
                            o.optString("en_text", ""),
                            o.optString("cn_text", ""),
                            o.optInt("has_question", 0)));
                }
            }
            Collections.sort(list, new Comparator<FineSentence>() {
                @Override
                public int compare(FineSentence a, FineSentence b) {
                    return Integer.compare(a.orderNo, b.orderNo);
                }
            });
            sentenceCache.put(groupId, list);
        }
        return Collections.unmodifiableList(sentenceCache.get(groupId));
    }

    @Override
    public ListenQuestion fineQuestionOf(String groupId, int orderNo) {
        if (orderNo <= 0) {
            return null;
        }
        for (ListenQuestion q : questionsOf(groupId)) {
            if (q.sentenceRef == orderNo) {
                return q;
            }
        }
        return null;
    }

    private List<ListenQuestion> questionsOf(String groupId) {
        if (groupId == null) {
            return Collections.emptyList();
        }
        if (!questionCache.containsKey(groupId)) {
            List<ListenQuestion> list = new ArrayList<>();
            JSONObject root = readGroupJson(groupId);
            JSONArray arr = root == null ? null : root.optJSONArray("questions");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) {
                        continue;
                    }
                    String qId = o.optString("q_id", "");
                    if (qId.isEmpty()) {
                        continue;
                    }
                    list.add(new ListenQuestion(
                            qId,
                            groupId,
                            o.optInt("order_no", 0),
                            o.optString("question_en", ""),
                            o.optString("option_a", ""),
                            o.optString("option_b", ""),
                            o.optString("option_c", ""),
                            o.optString("option_d", ""),
                            o.optString("correct_ans", "").trim().toUpperCase(Locale.US),
                            o.optString("analysis", ""),
                            o.optInt("audio_start_ms", 0),
                            o.optInt("audio_end_ms", 0),
                            o.optInt("sentence_ref", 0)));
                }
            }
            Collections.sort(list, new Comparator<ListenQuestion>() {
                @Override
                public int compare(ListenQuestion a, ListenQuestion b) {
                    return Integer.compare(a.orderNo, b.orderNo);
                }
            });
            questionCache.put(groupId, list);
        }
        return questionCache.get(groupId);
    }

    private JSONObject readGroupJson(String groupId) {
        String file = groupFileOf(groupId);
        if (file == null) {
            return null;
        }
        try {
            return new JSONObject(readText(file));
        } catch (JSONException | IOException e) {
            Log.w(TAG, "题组解析失败：" + groupId, e);
            return null;
        }
    }

    private ListenGroup loadGroup(String file) {
        if (file == null) {
            return null;
        }
        if (groupCache.containsKey(file)) {
            return groupCache.get(file);
        }
        ListenGroup group = null;
        try {
            JSONObject o = new JSONObject(readText(file));
            String gid = o.optString("group_id", "");
            if (!gid.isEmpty()) {
                group = new ListenGroup(
                        gid,
                        o.optInt("type", 0),
                        o.optString("source", ""),
                        o.optString("audio_path", ""),
                        o.optInt("duration_ms", 0),
                        o.optString("script_en", ""),
                        o.optString("script_cn", ""),
                        o.optInt("sentence_count", countSentences(o)));
            }
        } catch (JSONException | IOException e) {
            Log.w(TAG, "题组解析失败：" + file, e);
        }
        groupCache.put(file, group);
        return group;
    }

    private static int countSentences(JSONObject o) {
        JSONArray arr = o.optJSONArray("sentences");
        return arr == null ? 0 : arr.length();
    }

    /** groupId → manifest 里的文件路径；找不到时退回约定路径。 */
    private String groupFileOf(String groupId) {
        if (groupId == null) {
            return null;
        }
        for (String f : groupFiles) {
            if (f.endsWith("/" + groupId + ".json") || f.equals(groupId + ".json")) {
                return f;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- 词典

    @Override
    public DictEntry lookupWord(String rawWord) {
        String word = normalize(rawWord);
        if (word.isEmpty()) {
            return null;
        }
        for (String candidate : candidates(word)) {
            DictEntry hit = lookupExact(candidate);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    private DictEntry lookupExact(String word) {
        if (word.isEmpty() || !word.matches("[a-z][a-z'\\-]*")) {
            return null;
        }
        String letter = word.substring(0, 1);
        if (!dictShards.contains(letter)) {
            return null;
        }
        JSONObject shard = loadShard(letter);
        if (shard == null) {
            return null;
        }
        JSONObject entry = shard.optJSONObject(word);
        if (entry == null) {
            return null;
        }
        return new DictEntry(
                word,
                entry.optString("phonetic", ""),
                entry.optString("pos", ""),
                entry.optString("meaning", ""));
    }

    private JSONObject loadShard(String letter) {
        if (dictCache.containsKey(letter)) {
            return dictCache.get(letter);
        }
        JSONObject shard = null;
        try {
            shard = new JSONObject(readText("dict/" + letter + ".json"));
        } catch (JSONException | IOException e) {
            Log.w(TAG, "词典分片读取失败：" + letter, e);
        }
        dictCache.put(letter, shard);
        return shard;
    }

    /** 小写化并去掉首尾标点，保留词内连字符与撇号。 */
    private static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.toLowerCase(Locale.US).replaceAll("^[^a-z]+|[^a-z]+$", "");
    }

    /** 由屈折形式还原到可能的原形，按可信度排序，去重。 */
    private static List<String> candidates(String w) {
        Set<String> out = new LinkedHashSet<>();
        out.add(w);
        int n = w.length();
        if (w.endsWith("ies") && n > 4) {
            out.add(w.substring(0, n - 3) + "y");
        }
        if (w.endsWith("ied") && n > 4) {
            out.add(w.substring(0, n - 3) + "y");
        }
        if (w.endsWith("es") && n > 3) {
            out.add(w.substring(0, n - 2));
        }
        if (w.endsWith("s") && !w.endsWith("ss") && n > 2) {
            out.add(w.substring(0, n - 1));
        }
        if (w.endsWith("ed") && n > 3) {
            String base = w.substring(0, n - 2);
            out.add(base);
            out.add(base + "e");
            out.add(dedouble(base));
        }
        if (w.endsWith("ing") && n > 4) {
            String base = w.substring(0, n - 3);
            out.add(base);
            out.add(base + "e");
            out.add(dedouble(base));
        }
        if (w.endsWith("ly") && n > 4) {
            out.add(w.substring(0, n - 2));
        }
        return new ArrayList<>(out);
    }

    /** stopped → stop：末尾两个辅音相同时去掉一个。 */
    private static String dedouble(String base) {
        int n = base.length();
        if (n > 2) {
            char last = base.charAt(n - 1);
            if (last == base.charAt(n - 2) && "bcdfgklmnprstvz".indexOf(last) >= 0) {
                return base.substring(0, n - 1);
            }
        }
        return base;
    }

    // ---------------------------------------------------------------- 音频与自检

    @Override
    public List<String> audioRelativePaths() {
        return Collections.unmodifiableList(audioFiles);
    }

    @Override
    public String bankVersion() {
        return version;
    }

    @Override
    public BankReport validate() {
        List<String> problems = new ArrayList<>();

        List<ReadQuestion> reads = readQuestions();
        for (ReadQuestion q : reads) {
            if (q.questionEn.isEmpty()) {
                problems.add("[阅读] " + q.qId + " 题干为空");
            }
            if (!isOption(q.correctAns)) {
                problems.add("[阅读] " + q.qId + " correct_ans 不是 A~D：" + q.correctAns);
            }
            if (q.optionA.isEmpty() || q.optionB.isEmpty() || q.optionC.isEmpty() || q.optionD.isEmpty()) {
                problems.add("[阅读] " + q.qId + " 选项有空值");
            }
            if (q.keySentence.isEmpty()) {
                problems.add("[阅读] " + q.qId + " 缺 key_sentence，原文无法高亮");
            }
        }

        List<ListenGroup> groups = listenGroups(0);
        int questionCount = 0;
        int sentenceCount = 0;

        for (ListenGroup g : groups) {
            if (!audioFiles.contains(g.audioPath)) {
                problems.add("[音频] " + g.groupId + " 整段音频不在 bank_manifest.audio_files：" + g.audioPath);
            }
            if (g.durationMs <= 0) {
                problems.add("[题组] " + g.groupId + " duration_ms 非法：" + g.durationMs);
            }

            List<ListenQuestion> all = questionsOf(g.groupId);
            questionCount += all.size();

            Set<String> ids = new LinkedHashSet<>();
            for (ListenQuestion q : all) {
                if (!ids.add(q.qId)) {
                    problems.add("[题目] " + g.groupId + " q_id 重复：" + q.qId);
                }
                if (!isOption(q.correctAns)) {
                    problems.add("[题目] " + q.qId + " correct_ans 不是 A~D：" + q.correctAns);
                }
                if (q.questionEn.isEmpty()) {
                    problems.add("[题目] " + q.qId + " 题干为空");
                }
                if (q.optionA.isEmpty() || q.optionB.isEmpty() || q.optionC.isEmpty() || q.optionD.isEmpty()) {
                    problems.add("[题目] " + q.qId + " 选项有空值");
                }
                if (q.audioEndMs > g.durationMs || q.audioStartMs < 0 || q.audioEndMs < q.audioStartMs) {
                    problems.add("[题目] " + q.qId + " 答案区间越界："
                            + q.audioStartMs + "—" + q.audioEndMs + "，总时长 " + g.durationMs);
                }
                if (q.analysis.isEmpty()) {
                    problems.add("[题目] " + q.qId + " 缺解析");
                } else if (q.sentenceRef > 0 && !q.analysis.contains("第 " + q.sentenceRef + " 句")) {
                    problems.add("[题目] " + q.qId + " 解析未写明“答案对应第 " + q.sentenceRef + " 句音频”");
                }
            }

            List<FineSentence> sentences = fineSentences(g.groupId);
            sentenceCount += sentences.size();
            int expect = 1;
            for (FineSentence s : sentences) {
                if (s.orderNo != expect) {
                    problems.add("[句子] " + g.groupId + " 句子序号不连续：期望 " + expect + "，实际 " + s.orderNo);
                    expect = s.orderNo;
                }
                expect++;
                if (!audioFiles.contains(s.audioPath)) {
                    problems.add("[音频] " + g.groupId + " 第" + s.orderNo + "句不在白名单：" + s.audioPath);
                }
                if (s.enText.isEmpty() || s.cnText.isEmpty()) {
                    problems.add("[句子] " + g.groupId + " 第" + s.orderNo + "句中英文有空值");
                }
                ListenQuestion q = fineQuestionOf(g.groupId, s.orderNo);
                if (s.hasQuestion() && q == null) {
                    problems.add("[句子] " + g.groupId + " 第" + s.orderNo + "句标记 has_question=1 但没找到精听题");
                }
                if (!s.hasQuestion() && q != null) {
                    problems.add("[句子] " + g.groupId + " 第" + s.orderNo + "句配了精听题但 has_question=0");
                }
            }
            // 精听题的 sentence_ref 必须在句子范围内
            int maxSentence = sentences.size();
            for (ListenQuestion q : all) {
                if (q.sentenceRef > maxSentence) {
                    problems.add("[题目] " + q.qId + " sentence_ref 越界：" + q.sentenceRef
                            + "，只有 " + maxSentence + " 句");
                }
            }
        }

        int dictWords = 0;
        for (String letter : dictShards) {
            if (letter.length() != 1 || letter.charAt(0) < 'a' || letter.charAt(0) > 'z') {
                problems.add("[词典] dict_shards 含非法分片名：" + letter);
                continue;
            }
            JSONObject shard = loadShard(letter);
            if (shard == null) {
                problems.add("[词典] 分片读取失败：" + letter + ".json");
                continue;
            }
            JSONArray names = shard.names();
            if (names == null) {
                continue;
            }
            for (int i = 0; i < names.length(); i++) {
                String w = names.optString(i, "");
                dictWords++;
                if (w.isEmpty() || w.charAt(0) != letter.charAt(0)) {
                    problems.add("[词典] " + letter + ".json 里有不属于该首字母的词：" + w);
                }
                JSONObject e = shard.optJSONObject(w);
                if (e == null || e.optString("meaning", "").isEmpty()) {
                    problems.add("[词典] " + w + " 缺中文释义");
                }
            }
        }

        if (groups.isEmpty()) {
            problems.add("[题库] 没有任何听力题组，bank_manifest.group_files 是空的");
        }
        if (reads.isEmpty()) {
            problems.add("[题库] 没有任何阅读题");
        }

        boolean ok = problems.isEmpty();
        if (!ok) {
            Log.w(TAG, "题库自检发现 " + problems.size() + " 个问题");
        }
        return new BankReport(ok, problems, version, reads.size(), groups.size(),
                questionCount, sentenceCount, dictWords);
    }

    private static boolean isOption(String s) {
        return "A".equals(s) || "B".equals(s) || "C".equals(s) || "D".equals(s);
    }

    // ---------------------------------------------------------------- io

    private String readText(String path) throws IOException {
        InputStream in = null;
        try {
            in = assets.open(path);
            ByteArrayOutputStream bos = new ByteArrayOutputStream(4096);
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                    // 关闭失败不影响读取结果
                }
            }
        }
    }
}