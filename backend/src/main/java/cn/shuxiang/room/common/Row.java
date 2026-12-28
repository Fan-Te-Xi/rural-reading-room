package cn.shuxiang.room.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;

/** 数据库单行结果，键名采用前端使用的驼峰形式。读数值时统一通过 Number 兼容不同数据库的整数类型。 */
public class Row extends LinkedHashMap<String, Object> {
    /** 匹配数据库列名中的下划线和后一个小写字母，用于转换成驼峰命名。 */
    private static final java.util.regex.Pattern SEGMENT =
            java.util.regex.Pattern.compile("_([a-z])");

    /** 把 MyBatis-Plus 返回的列名和日期转换为前端使用的格式。 */
    public static Row fromMap(java.util.Map<String, Object> fields) {
        Row row = new Row();
        fields.forEach(row::put);
        return row;
    }

    /** 多表联查没有单个实体。MyBatis 写入每一列时，将 card_no 统一成 cardNo，日期转为 Java 时间类型。 */
    @Override
    public Object put(String key, Object value) {
        if (key.contains("_"))
            key =
                    SEGMENT.matcher(key)
                            .replaceAll(m -> m.group(1).toUpperCase(java.util.Locale.ROOT));
        if (value instanceof java.sql.Date date) value = date.toLocalDate();
        if (value instanceof java.sql.Timestamp time) value = time.toLocalDateTime();
        return super.put(key, value);
    }

    /** 读取当前记录的主键 id。联查时要先确认 SELECT 中的 id 属于哪张表。 */
    public long id() {
        return num("id");
    }

    /** 按列名取整数，统一转成 long。可能为 NULL 的外键请用 optionalId。 */
    public long num(String key) {
        return ((Number) get(key)).longValue();
    }

    /** 可选关联缺失时保留 null，避免误把未绑定的借阅证当作编号 0。 */
    public Long optionalId(String key) {
        return get(key) == null ? null : num(key);
    }

    /** 读取文字列。SQL 中的 card_no 会转成 cardNo。 */
    public String str(String key) {
        return (String) get(key);
    }

    /** 只有明确为 true 时才返回真，空值按未启用处理。 */
    public boolean flag(String key) {
        return Boolean.TRUE.equals(get(key));
    }

    /** 读取只含年月日的列，例如借单的应还日期 dueDate。 */
    public LocalDate date(String key) {
        return (LocalDate) get(key);
    }

    /** 读取带时分秒的列，例如借出时间 borrowedAt，尚未归还时 returnedAt 为空。 */
    public LocalDateTime time(String key) {
        return (LocalDateTime) get(key);
    }
}
