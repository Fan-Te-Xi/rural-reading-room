package cn.shuxiang.room.bootstrap;

import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.security.Actor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** 仅供首次安装填充演示数据和集成测试直接核对数据库，业务接口使用 Mapper。 */
@Component
public class SeedStore {
    /** 执行首次安装所需的数据库查询和写入。 */
    private final JdbcTemplate jdbc;

    /** 获取书屋时间、转换 JSON 数据并记录初始化操作。 */
    private final RoomSupport support;

    SeedStore(JdbcTemplate jdbc, RoomSupport support) {
        this.jdbc = jdbc;
        this.support = support;
    }

    public LocalDate today() {
        return support.today();
    }

    public LocalDateTime now() {
        return support.now();
    }

    public String encode(Object data) {
        return support.encode(data);
    }

    public Object decode(String data) {
        return support.decode(data);
    }

    public void audit(Actor actor, String action, Object target) {
        support.audit(actor, action, target);
    }

    /** 保留日期和时间的类型，将列别名转为驼峰字段，列表为空时返回空集合。 */
    public List<Row> rows(String sql, Object... args) {
        return jdbc.query(
                sql,
                (rs, n) -> {
                    Row row = new Row();
                    var meta = rs.getMetaData();
                    for (int i = 1; i <= meta.getColumnCount(); i++) {
                        String key = meta.getColumnLabel(i);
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
}
