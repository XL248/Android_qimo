package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

import java.io.File;

/**
 * MediaPlayer 的薄封装：只管「播 / 停 / 拖 / 循环 / 倍速」，不碰 UI。
 * 进度通过 Listener 推给页面，页面自己决定怎么画。
 */
public final class AudioPlayer {

    public interface Listener {
        void onPrepared(int durationMs);

        void onProgress(int positionMs);

        void onCompleted();

        void onError(String message);
    }

    private static final int TICK_MS = 200;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private Listener listener;
    private boolean looping;
    private float speed = 1.0f;
    private int durationMs;
    private boolean prepared;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (player != null && prepared) {
                try {
                    int pos = player.getCurrentPosition();
                    if (listener != null) {
                        listener.onProgress(pos);
                    }
                } catch (IllegalStateException ignored) {
                    // 播完释放的瞬间可能进来，忽略
                }
            }
            handler.postDelayed(this, TICK_MS);
        }
    };

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setLooping(boolean looping) {
        this.looping = looping;
        if (player != null) {
            player.setLooping(looping);
        }
    }

    public boolean isLooping() {
        return looping;
    }

    /** 倍速只在 API 23+ 生效，这里 minSdk 24，可以放心用。 */
    public void setSpeed(float speed) {
        this.speed = speed;
        if (player != null && prepared) {
            try {
                player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed));
            } catch (Exception ignored) {
                // 个别机器不支持，退回原速
            }
        }
    }

    public float speed() {
        return speed;
    }

    public void play(File file) {
        play(file, 0);
    }

    public void play(File file, int startMs) {
        loadInternal(file, startMs, true);
    }

    /** 只装载，不自动播放：准备完成后停在 startMs，等用户按播放键。 */
    public void load(File file) {
        load(file, 0);
    }

    public void load(File file, int startMs) {
        loadInternal(file, startMs, false);
    }

    private void loadInternal(File file, int startMs, boolean autoStart) {
        stop();
        if (file == null || !file.isFile()) {
            if (listener != null) {
                listener.onError("音频文件不存在");
            }
            return;
        }
        player = new MediaPlayer();
        prepared = false;
        durationMs = 0;
        try {
            player.setDataSource(file.getAbsolutePath());
            player.setLooping(looping);
            player.setOnPreparedListener(mp -> {
                prepared = true;
                durationMs = mp.getDuration();
                try {
                    if (speed != 1.0f) {
                        mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(speed));
                    }
                } catch (Exception ignored) {
                    // 同上
                }
                if (startMs > 0 && startMs < durationMs) {
                    mp.seekTo(startMs);
                }
                if (autoStart) {
                    mp.start();
                }
                if (listener != null) {
                    listener.onPrepared(durationMs);
                }
                handler.removeCallbacks(ticker);
                handler.post(ticker);
            });
            player.setOnCompletionListener(mp -> {
                if (listener != null) {
                    listener.onCompleted();
                }
            });
            player.setOnErrorListener((mp, what, extra) -> {
                prepared = false;
                if (listener != null) {
                    listener.onError("播放失败（" + what + "/" + extra + "）");
                }
                return true;
            });
            player.prepareAsync();
        } catch (Exception e) {
            prepared = false;
            if (listener != null) {
                listener.onError("打不开音频：" + e.getMessage());
            }
            stop();
        }
    }

    public void pause() {
        if (player != null && prepared && player.isPlaying()) {
            player.pause();
        }
    }

    public void resume() {
        if (player != null && prepared && !player.isPlaying()) {
            player.start();
        }
    }

    public void toggle() {
        if (player == null || !prepared) {
            return;
        }
        if (player.isPlaying()) {
            player.pause();
        } else {
            player.start();
        }
    }

    public boolean isPlaying() {
        try {
            return player != null && prepared && player.isPlaying();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public void seekTo(int ms) {
        if (player != null && prepared) {
            player.seekTo(Math.max(0, Math.min(ms, durationMs)));
        }
    }

    public int positionMs() {
        try {
            return player != null && prepared ? player.getCurrentPosition() : 0;
        } catch (IllegalStateException e) {
            return 0;
        }
    }

    public int durationMs() {
        return durationMs;
    }

    public boolean isPrepared() {
        return prepared;
    }

    public void stop() {
        handler.removeCallbacks(ticker);
        if (player != null) {
            try {
                player.reset();
            } catch (Exception ignored) {
                // ignore
            }
            try {
                player.release();
            } catch (Exception ignored) {
                // ignore
            }
            player = null;
        }
        prepared = false;
        durationMs = 0;
    }

    public void release() {
        stop();
        listener = null;
    }
}
