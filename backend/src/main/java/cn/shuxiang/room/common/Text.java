package cn.shuxiang.room.common;

/** 统一空文本与首尾空格的处理方式。 */
public final class Text {
    private Text() {}

    public static String clean(String s) {
        return s == null ? "" : s.strip();
    }
}
