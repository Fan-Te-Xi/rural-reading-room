package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.GeneratedId;
import cn.shuxiang.room.common.Row;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/** 工作流节点流转的数据库映射。参数按名称绑定，由编译器保留方法参数名。 */
public interface FlowEngineMapper {
    /** 查询节点角色权限。 */
    @Select(
            """
            select permissions from app_role where code=#{role}
            """)
    Row permissions(String role);

    /** 锁定并读取模板。 */
    @Select(
            """
            select * from flow_template where id=#{templateId} for update
            """)
    Row template(long templateId);

    /** 统计节点可用审批人。 */
    @Select(
            """
select count(*) from app_user where active=true and role_code=#{role} and (#{allowSelf}=true or id<>#{actorId})
""")
    long reviewers(String role, boolean allowSelf, long actorId);

    /** 保存审批实例及模板快照。 */
    @Insert(
            """
insert into flow_instance(template_id,template_rev,flow_name,title,purpose,object_id,nodes,
    step_no,assigned_role,state,initiator_id,created_at,payload,allow_self)
values(#{templateId},#{rev},#{name},#{title},#{purpose},#{objectId},#{nodes},1,#{role},'PENDING',#{actorId},#{now},#{payload},#{allowSelf})
""")
    @Options(useGeneratedKeys = true, keyColumn = "id", keyProperty = "key.id")
    int start(
            GeneratedId key,
            long templateId,
            long rev,
            String name,
            String title,
            String purpose,
            long objectId,
            String nodes,
            String role,
            long actorId,
            LocalDateTime now,
            String payload,
            boolean allowSelf);

    /** 追加操作记录。 */
    @Insert(
            """
insert into flow_history(instance_id,step_no,node_name,action,actor_id,comment_text,created_at)
values(#{id},#{step},#{node},#{action},#{userId},#{comment},#{now})
""")
    int appendHistory(
            long id,
            Integer step,
            String node,
            String action,
            long userId,
            String comment,
            LocalDateTime now);

    /** 处理前锁定当前申请。 */
    @Select(
            """
            select * from flow_instance where id=#{id} for update
            """)
    Row lockInstance(long id);

    /** 转交下一审核节点。 */
    @Update(
            """
update flow_instance set step_no=#{step},assigned_role=#{role},allow_self=#{allowSelf} where id=#{id}
""")
    int advance(Integer step, String role, boolean allowSelf, long id);

    /** 记录审批结论及结束时间。 */
    @Update(
            """
update flow_instance set state=#{state},finished_at=#{now},assigned_role=null where id=#{id}
""")
    int finish(String state, LocalDateTime now, long id);

    /** 核对活动结束时间。 */
    @Select(
            """
            select ends_at from reading_event where id=#{id} for update
            """)
    Row eventTime(long id);

    /** 同步活动发布状态。 */
    @Update(
            """
            update reading_event set state=#{state},rev=rev+1 where id=#{id} and state='PENDING'
            """)
    int completeEvent(String state, long id);

    /** 同步填表审批结果。 */
    @Update(
            """
            update form_entry set state=#{state} where id=#{id} and state='PENDING'
            """)
    int completeEntry(String state, long id);
}
