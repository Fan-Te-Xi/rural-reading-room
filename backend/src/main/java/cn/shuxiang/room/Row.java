package cn.shuxiang.room;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;

public class Row extends LinkedHashMap<String, Object> {
    public long id() { return num("id"); }
    public long num(String key) { return ((Number) get(key)).longValue(); }
    public Long optionalId(String key) { return get(key) == null ? null : num(key); }
    public String str(String key) { return (String) get(key); }
    public boolean flag(String key) { return Boolean.TRUE.equals(get(key)); }
    public LocalDate date(String key) { return (LocalDate) get(key); }
    public LocalDateTime time(String key) { return (LocalDateTime) get(key); }
}
