package cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract;


/**
 * 契约层统一异常。前端只需按 code 决定提示文案，不需要认识后端异常类型。
 */
public class ContractException extends RuntimeException {

    public static final int BAD_INPUT = 1001;
    public static final int USER_EXISTS = 1002;
    public static final int USER_NOT_FOUND = 1003;
    public static final int WRONG_PASSWORD = 1004;
    public static final int NOT_LOGGED_IN = 1005;
    public static final int DATA_MISSING = 1006;
    public static final int INTERNAL = 1099;

    public final int code;

    public ContractException(int code, String message) {
        super(message);
        this.code = code;
    }

    public ContractException(int code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }
}
