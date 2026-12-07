package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 极简后台任务：所有读写数据库/解析题库的动作都必须走这里，主线程只做渲染。
 *
 * <p>用固定两个线程而不是 new Thread()，避免连续翻题时线程数爆炸。
 */
public final class Tasks {

    private static final String TAG = "cet4-feature";

    /** 后台执行体。 */
    public interface Work<T> {
        T run() throws Exception;
    }

    /** 回主线程的出口；value 与 error 二者必有一。 */
    public interface Done<T> {
        void onResult(T value, Throwable error);
    }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
        AtomicInteger seq = new AtomicInteger(0);
        Thread t = new Thread(r, "cet4-work-" + seq.incrementAndGet());
        t.setDaemon(true);
        return t;
    });

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Tasks() {
    }

    public static <T> void run(final Work<T> work, final Done<T> done) {
        run(null, work, done);
    }

    /**
     * @param owner 页面销毁（或正在销毁）时丢弃回调，避免崩在已 detach 的 View 上
     */
    public static <T> void run(final Activity owner, final Work<T> work, final Done<T> done) {
        POOL.execute(() -> {
            T value = null;
            Throwable error = null;
            try {
                value = work.run();
            } catch (Throwable t) {
                error = t;
                Log.w(TAG, "后台任务失败: " + t.getClass().getSimpleName() + " " + t.getMessage());
            }
            final T fv = value;
            final Throwable fe = error;
            MAIN.post(() -> {
                if (owner != null && (owner.isFinishing() || owner.isDestroyed())) {
                    return;
                }
                done.onResult(fv, fe);
            });
        });
    }
}
