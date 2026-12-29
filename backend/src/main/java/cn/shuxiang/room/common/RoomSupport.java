package cn.shuxiang.room.common;

import cn.shuxiang.room.entity.AuditLog;
import cn.shuxiang.room.entity.RoomSettings;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.table.AuditLogTableMapper;
import cn.shuxiang.room.mapper.table.RoomSettingsTableMapper;
import cn.shuxiang.room.security.Actor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/** 各服务共用的业务时钟、JSON 转换和审计。数据库读写交给对应的 Mapper。 */
@Component
public class RoomSupport {

    /** 保存操作人、操作内容和操作时间。 */
    private final AuditLogTableMapper auditMapper;

    /** 查询当前书屋的名称和借阅规则。 */
    private final RoomSettingsTableMapper settingsMapper;

    /** 在 Java 对象和 JSON 文本之间转换数据。 */
    private final ObjectMapper json;

    /** 提供按书屋时区计算的日期和时间。 */
    private final Clock clock;

    /** 登录频率校验使用与书屋相同的时钟。 */
    public java.time.Instant instant() {
        return clock.instant();
    }

    RoomSupport(
            AuditLogTableMapper auditMapper,
            RoomSettingsTableMapper settingsMapper,
            ObjectMapper json,
            Clock clock) {
        this.auditMapper = auditMapper;
        this.settingsMapper = settingsMapper;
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
    public RoomSettings settings() {
        return Problem.require(settingsMapper.current());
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

    /** 审计与业务写入共用当前事务，出现异常时一起回滚。 */
    public void audit(Actor user, String action, Object target) {
        AuditLog log = new AuditLog();
        log.setActorId(user.id());
        log.setActorName(user.displayName());
        log.setOperation(action);
        log.setTarget(target.toString());
        log.setCreatedAt(now());
        Problem.changed(auditMapper.insert(log));
    }
}
