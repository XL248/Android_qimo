package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.api.StudyFacade;

/**
 * 把 assets 里的音频搬到 cacheDir：MediaPlayer 不能直接读 assets 的 FileDescriptor 路径，
 * 必须先落成真实文件。已存在且大小一致就跳过复制。
 */
public final class AudioAssets {

    private AudioAssets() {
    }

    public static File get(Context ctx, StudyFacade facade, String assetPath) throws IOException {
        if (assetPath == null || assetPath.isEmpty()) {
            throw new IOException("音频路径为空");
        }
        if (!facade.hasAudio(assetPath)) {
            throw new IOException("题库里没有登记这个音频：" + assetPath);
        }
        String resolved = facade.audioAssetPath(assetPath);
        if (resolved == null || resolved.isEmpty()) {
            resolved = assetPath;
        }
        File dir = new File(ctx.getCacheDir(), "cet4-audio");
        File out = new File(dir, resolved.replace('/', '_'));
        if (out.isFile() && out.length() > 0) {
            return out;
        }
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("无法创建缓存目录：" + dir);
        }
        long size = -1;
        InputStream in = null;
        FileOutputStream os = null;
        try {
            in = ctx.getAssets().open(resolved);
            os = new FileOutputStream(out);
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
            }
            os.flush();
            size = out.length();
        } finally {
            closeQuietly(in);
            closeQuietly(os);
        }
        if (size <= 0) {
            //noinspection ResultOfMethodCallIgnored
            out.delete();
            throw new IOException("音频解出来是空的：" + resolved);
        }
        return out;
    }

    /** 预热：进入播放页前把所有需要的音频都落盘，避免中途卡一下。 */
    public static void prefetch(Context ctx, StudyFacade facade, List<String> paths) {
        if (paths == null) {
            return;
        }
        for (String p : paths) {
            try {
                get(ctx, facade, p);
            } catch (IOException ignored) {
                // 单个失败不阻断，真正播放时会再报一次
            }
        }
    }

    private static void closeQuietly(java.io.Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException ignored) {
                // ignore
            }
        }
    }
}
