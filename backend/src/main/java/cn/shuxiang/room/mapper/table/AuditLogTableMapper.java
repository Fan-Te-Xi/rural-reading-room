package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.AuditLog;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.Map;

/** 记录系统操作并分页查询审计日志。 */
public interface AuditLogTableMapper extends BaseMapper<AuditLog> {
    /** 按操作名称、操作人或目标搜索日志，最新的排在前面。 */
    default Page<Row> logs(Page<Row> page, String term) {
        var query =
                Wrappers.<AuditLog>lambdaQuery()
                        .apply(
                                "lower(operation) like {0} escape '!' or lower(actor_name) like {0}"
                                        + " escape '!' or lower(target) like {0} escape '!'",
                                term)
                        .orderByDesc(AuditLog::getId);
        var results =
                selectMapsPage(
                        new Page<Map<String, Object>>(page.getCurrent(), page.getSize()), query);
        page.setTotal(results.getTotal());
        page.setRecords(results.getRecords().stream().map(Row::fromMap).toList());
        return page;
    }
}
