package cn.shuxiang.room.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;

/** 数据库单行结果，键名采用前端使用的驼峰形式。读数值时统一通过 Number 兼容不同数据库的整数类型。 */
public class Row extends LinkedHashMap<String, Object> {
    public long id() {
        return num("id");
    }

    public long num(String key) {
        return ((Number) get(key)).longValue();
    }

    /** 可选关联缺失时保留 null，避免误把未绑定的借阅证当作编号 0。 */
    public Long optionalId(String key) {
        return get(key) == null ? null : num(key);
    }

    public String str(String key) {
        return (String) get(key);
    }

    /** 只有明确为 true 时才返回真，空值按未启用处理。 */
    public boolean flag(String key) {
        return Boolean.TRUE.equals(get(key));
    }

    public LocalDate date(String key) {
        return (LocalDate) get(key);
    }

    public LocalDateTime time(String key) {
        return (LocalDateTime) get(key);
    }
}
