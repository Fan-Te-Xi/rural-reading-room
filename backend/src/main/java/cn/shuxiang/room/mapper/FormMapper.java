package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.FormDef;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 在线表单的数据库映射。参数按名称绑定，由编译器保留方法参数名。 */
public interface FormMapper extends BaseMapper<FormDef> {
    /** 按权限读取表单及提交次数。 */
    @Select(
            """
select f.*,t.name as flow_name,
  (select count(*) from form_entry x where x.form_id=f.id and (#{editor}=true or x.creator_id=#{actorId})) as entries
from form_def f left join flow_template t on t.id=f.flow_id
where (#{editor}=true or f.published=true) order by f.updated_at desc,f.id desc
""")
    List<Row> definitions(boolean editor, long actorId);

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
