package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.FormEntry;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Param;

/** 保存填报答案及审批状态。 */
public interface FormEntryTableMapper extends BaseMapper<FormEntry> {
    /** 普通用户只能看自己的填报记录，表单设计者可查看所有人的记录。 */
    default Page<Row> searchEntries(Page<Row> page, boolean editor, long actorId, Long formId) {
        var query =
                Wrappers.<FormEntry>query()
                        .eq(!editor, "e.creator_id", actorId)
                        .eq(formId != null, "e.form_id", formId)
                        .orderByDesc("e.id");
        return withCreator(page, query);
    }

    /** 分页读取答案和填报人姓名。 */
    Page<Row> withCreator(Page<Row> page, @Param(Constants.WRAPPER) QueryWrapper<FormEntry> query);

    /** 仅审批中的记录允许回写审批结果。 */
    default int complete(long id, String state) {
        return update(
                Wrappers.<FormEntry>lambdaUpdate()
                        .set(FormEntry::getState, state)
                        .eq(FormEntry::getId, id)
                        .eq(FormEntry::getState, "PENDING"));
    }
}
