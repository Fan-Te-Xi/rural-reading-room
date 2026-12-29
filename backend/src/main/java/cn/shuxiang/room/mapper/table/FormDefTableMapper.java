package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.FormDef;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 管理在线表单定义和可见范围。 */
public interface FormDefTableMapper extends BaseMapper<FormDef> {
    /** 设计者可看草稿，普通用户只能看到已发布的表单。 */
    default List<Row> definitions(boolean editor, long actorId) {
        var query =
                Wrappers.<FormDef>query()
                        .eq(!editor, "f.published", true)
                        .orderByDesc("f.updated_at", "f.id");
        return withCounts(editor, actorId, query);
    }

    /** 关联审批模板并只统计当前用户可见的填报次数。 */
    List<Row> withCounts(
            @Param("editor") boolean editor,
            @Param("actorId") long actorId,
            @Param(Constants.WRAPPER) QueryWrapper<FormDef> query);
}
