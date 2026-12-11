package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.app.AlertDialog;
import android.content.Context;
import android.util.TypedValue;
import android.widget.Toast;

import java.util.Locale;

import cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model.DictEntry;

/** 小工具集合：尺寸换算、提示、格式化。纯展示逻辑，不碰数据。 */
public final class Ui {

    private Ui() {
    }

    public static int dp(Context ctx, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                ctx.getResources().getDisplayMetrics()));
    }

    public static void toast(Context ctx, String text) {
        if (ctx != null && text != null) {
            Toast.makeText(ctx.getApplicationContext(), text, Toast.LENGTH_SHORT).show();
        }
    }

    public static void alert(Context ctx, String title, String message) {
        if (ctx == null) {
            return;
        }
        new AlertDialog.Builder(ctx)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("知道了", null)
                .show();
    }

    public static void confirm(Context ctx, String title, String message, final Runnable onOk) {
        if (ctx == null) {
            return;
        }
        new AlertDialog.Builder(ctx)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", (dialog, which) -> {
                    if (onOk != null) {
                        onOk.run();
                    }
                })
                .show();
    }

    /** 00:00 形式的时长。 */
    public static String clock(long ms) {
        if (ms < 0) {
            ms = 0;
        }
        long total = ms / 1000L;
        return String.format(Locale.US, "%02d:%02d", total / 60L, total % 60L);
    }

    /** 「1 分 05 秒」形式，用于列表里的音频时长。 */
    public static String duration(long ms) {
        long total = Math.max(0, ms) / 1000L;
        long min = total / 60L;
        long sec = total % 60L;
        return min > 0 ? (min + " 分 " + String.format(Locale.US, "%02d", sec) + " 秒")
                : (sec + " 秒");
    }

    public static String percent(double value) {
        return String.format(Locale.US, "%.0f%%", value * 100);
    }

    /** 把模块常量翻成中文名。 */
    public static String moduleName(int module) {
        switch (module) {
            case 1:
                return "阅读";
            case 2:
                return "听力";
            case 3:
                return "精听";
            default:
                return "练习";
        }
    }

    /**
     * 词典条目排版成一个浮层正文：音标单独一行、词性加粗感描述、释义保留换行。
     * 阅读页与精听页共用，避免两处各写一份导致显示不一致。
     */
    public static String dictText(DictEntry entry) {
        if (entry == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (entry.phonetic != null && !entry.phonetic.isEmpty()) {
            sb.append(entry.phonetic);
        }
        if (entry.pos != null && !entry.pos.isEmpty()) {
            if (sb.length() > 0) {
                sb.append("    ");
            }
            sb.append(entry.pos);
        }
        if (sb.length() > 0) {
            sb.append("\n\n");
        }
        sb.append(entry.meaning == null ? "" : entry.meaning);
        return sb.toString();
    }
}
