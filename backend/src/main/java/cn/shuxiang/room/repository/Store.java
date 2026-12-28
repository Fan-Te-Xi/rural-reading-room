package cn.shuxiang.room.repository;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.security.Actor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

import java.sql.*;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** 封装 Spring JDBC 常用操作。业务层提供固定 SQL 结构，用户数据按占位符绑定，查询结果映射为 Row。 */
@Component
public class Store {
    private static final java.util.regex.Pattern SNAKE_SEGMENT =
            java.util.regex.Pattern.compile("_([a-z])");
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final Clock clock;

    /** 登录频率校验使用与书屋相同的时钟。 */
    public java.time.Instant instant() {
        return clock.instant();
    }

    Store(JdbcTemplate jdbc, ObjectMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
    }

    /** 获取书屋时区的自然日，供到期判断和按日统计使用。 */
    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /** 生成精确到秒的业务时间，统一 H2、PostgreSQL 和浏览器之间的时间精度。 */
    public LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    /** 保留日期和时间的类型，将列别名转为驼峰字段，列表为空时返回空集合。 */
    public List<Row> rows(String sql, Object... args) {
        return jdbc.query(
                sql,
                (rs, n) -> {
                    Row row = new Row();
                    var meta = rs.getMetaData();
                    for (int i = 1; i <= meta.getColumnCount(); i++) {
                        String key = camel(meta.getColumnLabel(i));
                        Object value =
                                switch (meta.getColumnType(i)) {
                                    case Types.TIMESTAMP -> rs.getObject(i, LocalDateTime.class);
                                    case Types.DATE -> rs.getObject(i, LocalDate.class);
                                    default -> rs.getObject(i);
                                };
                        row.put(key, value);
                    }
                    return row;
                },
                args);
    }

    /** 把数据库命名如 due_date 转为接口字段 dueDate，生成器也遵循此规则。 */
    private static String camel(String column) {
        return SNAKE_SEGMENT
                .matcher(column.toLowerCase(Locale.ROOT))
                .replaceAll(m -> m.group(1).toUpperCase(Locale.ROOT));
    }

    /**
     * 按列名创建 Java 实体。例如查询 loan 表时，member_id 映射到 Loan.memberId()。找不到记录返回 null，查到多行则报错，避免把别人的记录当成本次结果。
     */
    public <T> T findEntity(Class<T> type, String sql, Object... args) {
        var rows =
                jdbc.query(
                        sql,
                        org.springframework.jdbc.core.DataClassRowMapper.newInstance(type),
                        args);
        return org.springframework.dao.support.DataAccessUtils.singleResult(rows);
    }

    /** 按唯一键查一条必需记录，查不到时与 one 的 404 行为一致。 */
    public <T> T entity(Class<T> type, String sql, Object... args) {
        T row = findEntity(type, sql, args);
        if (row == null) throw Problem.missing();
        return row;
    }

    /** 查询至多一行。无记录返回 null，结果不唯一视为程序错误。 */
    public Row find(String sql, Object... args) {
        var result = rows(sql, args);
        if (result.size() > 1) throw new IllegalStateException("Expected a unique row");
        return result.isEmpty() ? null : result.get(0);
    }

    /** 必须查到一条记录，找不到时抛出 404 业务异常，适合按主键读取。 */
    public Row one(String sql, Object... args) {
        Row row = find(sql, args);
        if (row == null) throw Problem.missing();
        return row;
    }

    /** 读取单个计数值，例如某张借阅证的未还册数。 */
    public long count(String sql, Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Long.class, args));
    }

    /** 执行参数化写入并返回受影响行数，由调用者决定是否允许零行。 */
    public int update(String sql, Object... args) {
        return jdbc.update(sql, args);
    }

    /** 要求恰好修改一行。版本不符或目标状态已变化时抛出冲突，避免向前端误报成功。 */
    public void change(String sql, Object... args) {
        if (update(sql, args) != 1) throw Problem.conflict("数据已变化，请刷新后重试");
    }

    /** 插入后由 JDBC 读取数据库生成的 id，供同一事务内建立外键关联。 */
    public long insert(String sql, Object... args) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(
                connection -> {
                    PreparedStatement ps = connection.prepareStatement(sql, new String[] {"id"});
                    // 数组从 0 开始，SQL 参数位置从 1 开始。args[0] 对应第一处问号。
                    for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
                    return ps;
                },
                keys);
        // 返回本次 INSERT 生成的主键。例如借书时返回借单号，不能拿全表最大的编号猜测。
        return Objects.requireNonNull(keys.getKey()).longValue();
    }

    /** 统一分页响应。items 为当前页数据，total 为筛选后的总数，page 从 1 开始。 */
    public record Page(List<Row> items, long total, int page, int size) {}

    /** 先统计总数再查询当前页。排序字段由业务代码固定，页大小最多 100 条。 */
    public Page page(String select, String order, int page, int size, Object... args) {
        Problem.check(page > 0 && page <= 1_000_000 && size > 0 && size <= 100, "分页参数有误");
        long total = count("select count(*) from (" + select + ") matches_", args);
        Object[] query = Arrays.copyOf(args, args.length + 2);
        query[args.length] = size;
        query[args.length + 1] = (page - 1) * size;
        return new Page(
                rows(select + " order by " + order + " limit ? offset ?", query),
                total,
                page,
                size);
    }

    /** 转义 LIKE 中的通配符，配合 SQL 的 ESCAPE 子句，让百分号和下划线按原字符检索。 */
    public static String search(String q) {
        Problem.check(q.length() <= 120, "搜索内容过长");
        return "%"
                + q.strip()
                        .toLowerCase(Locale.ROOT)
                        .replace("!", "!!")
                        .replace("%", "!%")
                        .replace("_", "!_")
                + "%";
    }

    /** 读取 id 固定为 1 的单条书屋规则。 */
    public Row settings() {
        return one("select * from room_settings where id=1");
    }

    /** 在调用方的事务中写入操作者编号、姓名快照、动作、目标和时间，供日后追踪。 */
    public void audit(Actor user, String action, Object target) {
        update(
                "insert into audit_log(actor_id,actor_name,operation,target,created_at)"
                        + " values(?,?,?,?,?)",
                user.id(),
                user.displayName(),
                action,
                target.toString(),
                now());
    }

    /** 将字段定义、节点或答案序列化为 JSON 文本，写入快照列。 */
    public String encode(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException(e);
        }
    }

    /** 按指定元素类型还原字段或流程节点，避免调用方自行强制转换。 */
    public <T> List<T> decodeList(String data, Class<T> element) {
        JavaType type = json.getTypeFactory().constructCollectionType(List.class, element);
        try {
            return json.readValue(data, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 将通用业务快照还原为可返回给前端的数据结构。 */
    public Object decode(String data) {
        try {
            return json.readValue(data, Object.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
