package cn.shuxiang.room.mapper;

import org.apache.ibatis.annotations.Insert;

import java.time.LocalDateTime;

/** 记录谁在什么时间对哪条数据进行了操作。 */
public interface AuditMapper {
    @Insert(
            "insert into audit_log(actor_id,actor_name,operation,target,created_at)"
                    + " values(#{id},#{name},#{action},#{target},#{now})")
    int append(long id, String name, String action, String target, LocalDateTime now);
}
