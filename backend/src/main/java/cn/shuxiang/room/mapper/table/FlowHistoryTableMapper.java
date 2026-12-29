package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.FlowHistory;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 记录每一步审批的办理人和处理意见。 */
public interface FlowHistoryTableMapper extends BaseMapper<FlowHistory> {
    /** 检查用户是否办理过指定申请，决定他能否查看详情。 */
    default boolean participated(long instanceId, long actorId) {
        return exists(
                Wrappers.<FlowHistory>lambdaQuery()
                        .eq(FlowHistory::getInstanceId, instanceId)
                        .eq(FlowHistory::getActorId, actorId));
    }

    /** 按操作先后顺序查询审批历史。 */
    default List<Row> listByInstance(long id) {
        return withActor(Wrappers.<FlowHistory>query().eq("h.instance_id", id).orderByAsc("h.id"));
    }

    /** 关联办理人的显示名称。 */
    List<Row> withActor(@Param(Constants.WRAPPER) QueryWrapper<FlowHistory> query);
}
