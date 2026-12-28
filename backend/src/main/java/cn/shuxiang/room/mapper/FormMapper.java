package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.GeneratedId;
import cn.shuxiang.room.common.Row;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/** 在线表单的数据库映射。参数按名称绑定，由编译器保留方法参数名。 */
public interface FormMapper {
    /** 按权限读取表单及提交次数。 */
    @Select(
            """
select f.*,t.name as flow_name,
  (select count(*) from form_entry x where x.form_id=f.id and (#{editor}=true or x.creator_id=#{actorId})) as entries
from form_def f left join flow_template t on t.id=f.flow_id
where (#{editor}=true or f.published=true) order by f.updated_at desc,f.id desc
""")
    List<Row> definitions(boolean editor, long actorId);

    /** 检查关联流程的用途与状态。 */
    @Select(
            """
            select purpose,enabled from flow_template where id=#{id} for update
            """)
    Row template(Long id);

    /** 新建表单。 */
    @Insert(
            """
insert into form_def(name,description,fields_json,flow_id,published,updated_at) values(#{name},#{description},#{fields},#{flowId},#{published},#{now})
""")
    @Options(useGeneratedKeys = true, keyColumn = "id", keyProperty = "key.id")
    int create(
            GeneratedId key,
            String name,
            String description,
            String fields,
            Long flowId,
            boolean published,
            LocalDateTime now);

    /** 更新表单及版本。 */
    @Update(
            """
update form_def set name=#{name},description=#{description},fields_json=#{fields},flow_id=#{flowId},published=#{published},updated_at=#{now},rev=rev+1
where id=#{id} and rev=#{rev}
""")
    int edit(
            String name,
            String description,
            String fields,
            Long flowId,
            boolean published,
            LocalDateTime now,
            long id,
            Integer rev);

    /** 提交前锁定表单定义。 */
    @Select(
            """
            select * from form_def where id=#{id} for update
            """)
    Row lockForm(long id);

    /** 保存答案和字段快照。 */
    @Insert(
            """
insert into form_entry(form_id,form_name,form_rev,fields_json,answers_json,state,creator_id,created_at)
values(#{id},#{name},#{rev},#{fields},#{answers},#{state},#{actorId},#{now})
""")
    @Options(useGeneratedKeys = true, keyColumn = "id", keyProperty = "key.id")
    int submit(
            GeneratedId key,
            long id,
            String name,
            Integer rev,
            String fields,
            String answers,
            String state,
            long actorId,
            LocalDateTime now);

    /** 设计者可查全部记录，其他用户只查自己的提交。 */
    @Select(
            """
<script>
        select e.*,u.display_name as creator from form_entry e join app_user u on u.id=e.creator_id
        where (#{editor}=true or e.creator_id=#{actorId})
        <if test="formId != null"> and e.form_id=#{formId} </if>
        order by e.id desc
        </script>
""")
    Page<Row> entries(Page<Row> page, boolean editor, long actorId, Long formId);
}
