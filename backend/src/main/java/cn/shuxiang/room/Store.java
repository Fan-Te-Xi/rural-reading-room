package cn.shuxiang.room;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.*;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

/** Small JDBC boundary. Queries supply their own fixed column lists, values are always bound. */
@Component
public class Store {
    private static final java.util.regex.Pattern SNAKE_SEGMENT=java.util.regex.Pattern.compile("_([a-z])");
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    final Clock clock;

    Store(JdbcTemplate jdbc, ObjectMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
    }

    public LocalDate today() { return LocalDate.now(clock); }
    public LocalDateTime now() { return LocalDateTime.now(clock).withNano(0); }

    public List<Row> rows(String sql, Object... args) {
        return jdbc.query(sql, (rs, n) -> {
            Row row = new Row();
            var meta = rs.getMetaData();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                String key = camel(meta.getColumnLabel(i));
                Object value = switch (meta.getColumnType(i)) {
                    case Types.TIMESTAMP -> rs.getObject(i, LocalDateTime.class);
                    case Types.DATE -> rs.getObject(i, LocalDate.class);
                    default -> rs.getObject(i);
                };
                row.put(key, value);
            }
            return row;
        }, args);
    }

    private static String camel(String column) {
        return SNAKE_SEGMENT.matcher(column.toLowerCase(Locale.ROOT))
            .replaceAll(m -> m.group(1).toUpperCase(Locale.ROOT));
    }

    public Row find(String sql, Object... args) {
        var result = rows(sql, args);
        if (result.size() > 1) throw new IllegalStateException("Expected a unique row");
        return result.isEmpty() ? null : result.get(0);
    }

    public Row one(String sql, Object... args) {
        Row row = find(sql, args);
        if (row == null) throw Problem.missing();
        return row;
    }

    public long count(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Long.class, args));
    }

    public int update(String sql, Object... args) {
        return jdbc.update(sql, args);
    }

    public void change(String sql, Object... args) {
        if (update(sql, args) != 1) throw Problem.conflict("数据已变化，请刷新后重试");
    }

    public long insert(String sql, Object... args) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, new String[]{"id"});
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, keys);
        return Objects.requireNonNull(keys.getKey()).longValue();
    }

    public record Page(List<Row> items, long total, int page, int size) {}

    public Page page(String select, String order, int page, int size, Object... args) {
        Problem.check(page > 0 && page <= 1_000_000 && size > 0 && size <= 100, "分页参数有误");
        long total = count("select count(*) from (" + select + ") matches_", args);
        Object[] query = Arrays.copyOf(args, args.length + 2);
        query[args.length] = size;
        query[args.length + 1] = (page - 1) * size;
        return new Page(rows(select + " order by " + order + " limit ? offset ?", query), total, page, size);
    }

    public static String search(String q) {
        Problem.check(q.length() <= 120, "搜索内容过长");
        return "%" + q.strip().toLowerCase(Locale.ROOT).replace("!", "!!")
            .replace("%", "!%").replace("_", "!_") + "%";
    }

    public Row settings() { return one("select * from room_settings where id=1"); }

    public void audit(Actor user, String action, Object target) {
        update("insert into audit_log(actor_id,actor_name,operation,target,created_at) values(?,?,?,?,?)",
                user.id(), user.displayName(), action, target.toString(), now());
    }

    public String encode(Object value) {
        try { return json.writeValueAsString(value); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException(e); }
    }

    public <T> List<T> decodeList(String data, Class<T> element) {
        JavaType type = json.getTypeFactory().constructCollectionType(List.class, element);
        try { return json.readValue(data, type); }
        catch (JsonProcessingException e) { throw new IllegalStateException(e); }
    }

    public Object decode(String data) {
        try { return json.readValue(data, Object.class); }
        catch (JsonProcessingException e) { throw new IllegalStateException(e); }
    }
}
