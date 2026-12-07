package cn.edu.sicnu.cs.stu.baixinyuan.cet4.bank;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.BankApi;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.BankReport;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.DictEntry;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.FineSentence;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenGroup;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ListenQuestion;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.ReadQuestion;

/**
 * 在 JVM 上真实读取 assets，逐条验证 BankApi 的语义。
 * <p>只用于本地验收，不提交（build.gradle.kts 里的 testImplementation 同样是临时的）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AssetBankRepositoryTest {

    private BankApi bank;

    @Before
    public void setUp() {
        Context ctx = RuntimeEnvironment.getApplication();
        BankProvider.reset();
        bank = BankProvider.get(ctx);
    }

    @Test
    public void manifest_isComplete() {
        assertEquals("2026.12.06", bank.bankVersion());
        assertEquals(14, bank.audioRelativePaths().size());
        assertTrue(bank.audioRelativePaths().contains("audio/L2024_12_C1/full.mp3"));
    }

    @Test
    public void read_isReadable() {
        List<ReadQuestion> all = bank.readQuestions();
        assertEquals(4, all.size());

        ReadQuestion q = bank.readQuestion("read_2024_12_001");
        assertNotNull(q);
        assertTrue(q.correctAns.matches("[ABCD]"));
        assertTrue(q.keySentence != null && !q.keySentence.trim().isEmpty());
        assertNull(bank.readQuestion("read_not_exist"));

        int words = q.articleEn.trim().split("\\s+").length;
        assertTrue("文章词数应在 30~80，实际 " + words, words >= 30 && words <= 80);
    }

    @Test
    public void listenGroups_filterByType() {
        assertEquals(2, bank.listenGroups(0).size());
        assertEquals(0, bank.listenGroups(1).size());

        List<ListenGroup> conv = bank.listenGroups(2);
        assertEquals(1, conv.size());
        assertEquals("L2024_12_C1", conv.get(0).groupId);
        assertEquals("长对话", conv.get(0).typeName());

        List<ListenGroup> passage = bank.listenGroups(3);
        assertEquals(1, passage.size());
        assertEquals("篇章", passage.get(0).typeName());

        assertNotNull(bank.listenGroup("L2024_12_P1"));
        assertNull(bank.listenGroup("L_not_exist"));
    }

    @Test
    public void listenQuestions_excludeFineListening() {
        List<ListenQuestion> qs = bank.listenQuestions("L2024_12_C1");
        assertEquals(3, qs.size());
        for (ListenQuestion q : qs) {
            assertEquals("整体听力页不应出现精听题", 0, q.sentenceRef);
            assertTrue(q.qId.startsWith("L2024_12_C1"));
            assertTrue(q.correctAns.matches("[ABCD]"));
            assertTrue(q.audioEndMs > q.audioStartMs);
        }
        assertEquals(2, bank.listenQuestions("L2024_12_P1").size());
    }

    @Test
    public void fineSentences_andBoundQuestion() {
        List<FineSentence> sentences = bank.fineSentences("L2024_12_C1");
        assertEquals(8, sentences.size());
        assertEquals(1, sentences.get(0).orderNo);
        assertTrue(sentences.get(0).audioPath.startsWith("audio/L2024_12_C1/"));

        ListenQuestion f = bank.fineQuestionOf("L2024_12_C1", 3);
        assertNotNull("第 3 句应配精听题", f);
        assertTrue(f.qId.endsWith("_f1"));
        assertEquals(3, f.sentenceRef);

        assertNull("第 1 句没有配题", bank.fineQuestionOf("L2024_12_C1", 1));
    }

    @Test
    public void lookupWord_handlesInflection() {
        DictEntry e = bank.lookupWord("abandon");
        assertNotNull(e);
        assertEquals("abandon", e.word);
        assertNotNull("大写应能查到", bank.lookupWord("Abandoned"));
        assertNotNull("复数应能还原", bank.lookupWord("strategies"));
        assertNull("未收录应返回 null", bank.lookupWord("zzzznotaword"));
    }

    @Test
    public void validate_reportsHealthy() {
        BankReport r = bank.validate();
        assertTrue("自检不应有问题：" + r.problems, r.ok);
        assertEquals(4, r.readCount);
        assertEquals(2, r.groupCount);
        assertEquals(8, r.listenQuestionCount);
        assertEquals(12, r.sentenceCount);
        assertEquals(40, r.dictWordCount);
        System.out.println("[BANK] " + r.summaryLine());
    }
}