package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.GeneratedId;
import cn.shuxiang.room.common.Row;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/** 审批模板和申请查询的数据库映射。参数按名称绑定，由编译器保留方法参数名。 */
public interface FlowMapper {
    String SUMMARY =
            """
select f.id,f.title,f.template_id,f.template_rev,f.flow_name,f.purpose,f.object_id,
    f.step_no,f.nodes,f.assigned_role,f.state,f.initiator_id,f.created_at,f.finished_at,
    u.display_name as initiator,r.label as role_label
from flow_instance f join app_user u on u.id=f.initiator_id
left join app_role r on f.assigned_role=r.code
""";

    /** 按权限列出流程模板。 */
    @Select(
            """
            select * from flow_template where (#{all}=true or enabled=true) order by id
            """)
    List<Row> templates(boolean all);

    /** 查询审批角色。 */
    @Select(
            """
            select code,label,permissions from app_role order by code
            """)
    List<Row> reviewRoles();

    /** 新建模板。 */
    @Insert(
            """
insert into flow_template(name,purpose,nodes,enabled) values(#{name},#{purpose},#{nodes},#{enabled})
""")
    @Options(useGeneratedKeys = true, keyColumn = "id", keyProperty = "key.id")
    int addTemplate(GeneratedId key, String name, String purpose, String nodes, boolean enabled);

    /** 编辑前锁定模板。 */
    @Select(
            """
            select id from flow_template where id=#{id} for update
            """)
    Row lockTemplate(long id);

    /** 统计引用模板的已发布表单。 */
    @Select(
            """
            select count(*) from form_def where flow_id=#{id} and published=true
            """)
    long publishedForms(long id);

    /** 按版本修改模板。 */
    @Update(
            """
update flow_template set name=#{name},nodes=#{nodes},enabled=#{enabled},rev=rev+1 where id=#{id} and rev=#{rev} and purpose=#{purpose}
""")
    int editTemplate(
            String name, String nodes, boolean enabled, long id, Integer rev, String purpose);

    /** 根据视图和当前身份筛选审批记录。 */
    @Select(
            """
<script>
select f.id,f.title,f.template_id,f.template_rev,f.flow_name,f.purpose,f.object_id,
    f.step_no,f.nodes,f.assigned_role,f.state,f.initiator_id,f.created_at,f.finished_at,
    u.display_name as initiator,r.label as role_label
from flow_instance f join app_user u on u.id=f.initiator_id
left join app_role r on f.assigned_role=r.code

        <choose>
          <when test="tab == 'mine'">where f.initiator_id=#{actorId}</when>
          <when test="tab == 'done'">where exists(select 1 from flow_history h where h.instance_id=f.id
            and h.actor_id=#{actorId} and h.action in ('APPROVE','REJECT'))</when>
          <when test="tab == 'todo'">where f.state='PENDING' and f.assigned_role=#{role}
            and (f.initiator_id != #{actorId} or f.allow_self=true)</when>
          <otherwise>where #{admin}=true or f.initiator_id=#{actorId}
            or (f.assigned_role=#{role} and f.state='PENDING')
            or exists(select 1 from flow_history h where h.instance_id=f.id and h.actor_id=#{actorId})</otherwise>
        </choose>
        order by f.id desc
        </script>
""")
    Page<Row> flows(Page<Row> page, String tab, long actorId, String role, boolean admin);

    /** 查询单个流程摘要。 */
    @Select(
            SUMMARY
                    + """
                       where f.id=#{id}
                      """)
    Row summary(long id);

    /** 判断本人是否办理过此申请。 */
    @Select(
            """
            select count(*) from flow_history where instance_id=#{id} and actor_id=#{actorId}
            """)
    long participated(long id, long actorId);

    /** 查询提交时的业务快照。 */
    @Select(
            """
            select payload from flow_instance where id=#{id}
            """)
    Row payload(long id);

    /** 按顺序查看审核记录。 */
    @Select(
            """
select h.step_no,h.node_name,h.action,h.comment_text,h.created_at,u.display_name as actor
from flow_history h join app_user u on u.id=h.actor_id where h.instance_id=#{id} order by h.id
""")
    List<Row> history(long id);
}
