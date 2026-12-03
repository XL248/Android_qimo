package cn.edu.sicnu.cs.stu.baixinyuan.cet4.store;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * 本地库。表结构与设计文档第 5 章一致：题目表不入库（题库由 :data:bank 只读解析），
 * 这里只存用户产生的数据。
 * <p>升级策略：课程项目阶段直接重建用户数据表，避免写一堆迁移脚本；发版前须换成真实迁移。
 */
final class StoreDatabase extends SQLiteOpenHelper {

    static final String DB_NAME = "cet4_study.db";
    static final int DB_VERSION = 1;

    StoreDatabase(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE tb_user ("
                + "user_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "username TEXT NOT NULL UNIQUE,"
                + "password_hash TEXT NOT NULL,"
                + "salt TEXT NOT NULL,"
                + "nickname TEXT NOT NULL,"
                + "total_score INTEGER NOT NULL DEFAULT 0,"
                + "level INTEGER NOT NULL DEFAULT 0,"
                + "created_at INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE tb_answer_record ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "q_id TEXT NOT NULL,"
                + "module INTEGER NOT NULL,"
                + "group_id TEXT,"
                + "user_answer TEXT NOT NULL,"
                + "is_correct INTEGER NOT NULL,"
                + "answered_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX idx_answer_user ON tb_answer_record(user_id, module)");
        db.execSQL("CREATE INDEX idx_answer_user_q ON tb_answer_record(user_id, q_id)");

        db.execSQL("CREATE TABLE tb_score_record ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "module INTEGER NOT NULL,"
                + "q_id TEXT NOT NULL,"
                + "delta INTEGER NOT NULL,"
                + "reason TEXT NOT NULL,"
                + "balance_after INTEGER NOT NULL,"
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX idx_score_user ON tb_score_record(user_id)");

        db.execSQL("CREATE TABLE tb_error_record ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "q_id TEXT NOT NULL,"
                + "module INTEGER NOT NULL,"
                + "group_id TEXT,"
                + "question_stem TEXT,"
                + "source TEXT,"
                + "wrong_answer TEXT NOT NULL,"
                + "correct_answer TEXT NOT NULL,"
                + "wrong_times INTEGER NOT NULL DEFAULT 1,"
                + "status INTEGER NOT NULL DEFAULT 0,"
                + "last_time INTEGER NOT NULL,"
                + "UNIQUE(user_id, q_id))");
        db.execSQL("CREATE INDEX idx_error_user ON tb_error_record(user_id, module)");

        db.execSQL("CREATE TABLE tb_progress ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "group_id TEXT NOT NULL,"
                + "module INTEGER NOT NULL,"
                + "current_index INTEGER NOT NULL DEFAULT 0,"
                + "played_ms INTEGER NOT NULL DEFAULT 0,"
                + "saved_at INTEGER NOT NULL,"
                + "UNIQUE(user_id, group_id))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS tb_progress");
        db.execSQL("DROP TABLE IF EXISTS tb_error_record");
        db.execSQL("DROP TABLE IF EXISTS tb_score_record");
        db.execSQL("DROP TABLE IF EXISTS tb_answer_record");
        db.execSQL("DROP TABLE IF EXISTS tb_user");
        onCreate(db);
    }
}
