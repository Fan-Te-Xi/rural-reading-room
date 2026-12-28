package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.FlowTemplate;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 审批模板和申请查询的数据库映射。参数按名称绑定，由编译器保留方法参数名。 */
public interface FlowMapper extends BaseMapper<FlowTemplate> {
    /** 查询审批申请、发起人和当前审批角色的 SQL。 */
    String SUMMARY =
            """
select f.id,f.title,f.template_id,f.template_rev,f.flow_name,f.purpose,f.object_id,
    f.step_no,f.nodes,f.assigned_role,f.state,f.initiator_id,f.created_at,f.finished_at,
    u.display_name as initiator,r.label as role_label
from flow_instance f join app_user u on u.id=f.initiator_id
left join app_role r on f.assigned_role=r.code
""";

    /** 加锁后再检查模板，以免编辑与送审同时发生。 */
    default FlowTemplate lockTemplate(long id) {
        return selectOne(
                Wrappers.<FlowTemplate>lambdaQuery()
                        .eq(FlowTemplate::getId, id)
                        .last("FOR UPDATE"));
    }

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

    /** 按顺序查看审核记录。 */
    @Select(
            """
select h.step_no,h.node_name,h.action,h.comment_text,h.created_at,u.display_name as actor
from flow_history h join app_user u on u.id=h.actor_id where h.instance_id=#{id} order by h.id
""")
    List<Row> history(long id);
}
