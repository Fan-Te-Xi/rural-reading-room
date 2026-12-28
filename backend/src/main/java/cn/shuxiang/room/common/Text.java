package cn.shuxiang.room.common;

/** 统一空文本与首尾空格的处理方式。 */
public final class Text {
    private Text() {}

    /** 可选文本为空时保存为空串，有内容时去掉两端多余空格。 */
    public static String clean(String s) {
        return s == null ? "" : s.strip();
    }
}
