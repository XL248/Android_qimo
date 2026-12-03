package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract.model;


/** 当前登录用户。levelName 由 Policy 计算，后端不落库展示文案。 */
public final class UserProfile {

    public final long userId;
    public final String username;
    public final String nickname;
    public final int totalScore;
    public final int level;
    public final String levelName;
    public final long createdAt;

    public UserProfile(long userId, String username, String nickname, int totalScore,
                       int level, String levelName, long createdAt) {
        this.userId = userId;
        this.username = username;
        this.nickname = nickname;
        this.totalScore = totalScore;
        this.level = level;
        this.levelName = levelName;
        this.createdAt = createdAt;
    }
}
