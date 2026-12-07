package cn.edu.sicnu.cs.stu.baixinyuan.android_qimo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.bank.BankProvider;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.ContractException;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StudyFacade;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.BankReport;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.UserProfile;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature.FeatureHost;
import cn.edu.sicnu.cs.stu.baixinyuan.cet4.store.StoreProvider;

/**
 * 骨架连通性测试：只验证「装配 + 契约 + 空实现」这条骨架是通的，
 * 不验证任何业务逻辑（业务由三个模块各自实现后再加自己的测试）。
 *
 * <p>三个模块都实现完之后，这个测试应当继续通过；如果它红了，说明有人动了契约或装配。
 */
@RunWith(AndroidJUnit4.class)
public class SkeletonSmokeTest {

    private Context ctx;

    @Before
    public void setUp() {
        ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        // 设备上可能残留"记住我"的登录态；冒烟测试统一从登出态开始，
        // 否则 currentUserId()/stats() 的断言会随上一次手动操作漂移。
        if (FeatureHost.installed()) {
            FeatureHost.facade().logout();
        }
    }

    @Test
    public void assemblyIsWired() {
        assertTrue("Cet4App 应已装配 FeatureHost", FeatureHost.installed());

        StudyFacade facade = FeatureHost.facade();
        assertNotNull(facade);

        // 未登录态：userId 应为 0，且不抛异常
        assertEquals(0L, facade.currentUserId());
    }

    @Test
    public void contractLayersAreReachable() {
        assertNotNull("BankApi 应能从 BankProvider 拿到", BankProvider.get(ctx));
        assertNotNull("StoreApi 应能从 StoreProvider 拿到", StoreProvider.get(ctx));
    }

    @Test
    public void bankReadPathDoesNotCrash() {
        BankReport report = BankProvider.get(ctx).validate();
        assertNotNull(report);
        // 题库已接入：校验应通过，且各项数量为正
        assertTrue("题库校验应通过，问题：" + report.problems, report.ok);
        assertTrue(report.readCount > 0);
        assertTrue(report.groupCount > 0);
        assertTrue(report.sentenceCount > 0);
        assertTrue(report.dictWordCount > 0);

        // 读接口在空实现下返回空集合，不抛异常（前端据此显示空态）
        assertNotNull(BankProvider.get(ctx).readQuestions());
        assertNotNull(BankProvider.get(ctx).listenGroups(0));
        assertNotNull(BankProvider.get(ctx).audioRelativePaths());
    }

    @Test
    public void storeWritePathFailsSafely() {
        // 骨架阶段这里是「空实现必须抛 INTERNAL」；:data:store 落地之后，
        // 这里改成验真实注册链路能通 —— 冒烟测试的职责是「装配是通的」，
        // 业务细节由 data/store 自己的 StoreApiTest 覆盖。
        String name = "tester" + (System.currentTimeMillis() % 100000000L);
        UserProfile profile = StoreProvider.get(ctx).register(name, "123456");
        assertNotNull(profile);
        assertTrue(profile.userId > 0);
        assertEquals(name, profile.username);
        assertEquals(0, profile.totalScore);
    }

    @Test
    public void unloggedSubmitIsRejected() {
        StudyFacade facade = FeatureHost.facade();
        try {
            facade.stats();
            fail("未登录时不应拿到统计");
        } catch (ContractException e) {
            assertEquals(ContractException.NOT_LOGGED_IN, e.code);
        }
    }
}
