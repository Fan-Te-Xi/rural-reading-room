package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.entity.FlowTemplate;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

/** 维护审批模板，编辑或送审前锁定目标模板。 */
public interface FlowTemplateTableMapper extends BaseMapper<FlowTemplate> {
    /** 加锁后再检查模板，以免编辑与送审同时发生。 */
    default FlowTemplate lockTemplate(long id) {
        return selectOne(
                Wrappers.<FlowTemplate>lambdaQuery()
                        .eq(FlowTemplate::getId, id)
                        .last("FOR UPDATE"));
    }
}
