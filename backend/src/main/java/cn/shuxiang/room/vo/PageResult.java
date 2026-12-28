package cn.shuxiang.room.vo;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.exception.Problem;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

/** 统一分页格式。items 是当前页，total 是满足条件的总条数，page 从 1 开始。 */
public record PageResult(List<Row> items, long total, int page, int size) {
    /** 先校验页码。关闭简化计数 SQL 的优化，避免复杂联查丢失筛选条件。 */
    public static Page<Row> request(int page, int size) {
        Problem.check(page > 0 && page <= 1_000_000 && size > 0 && size <= 100, "分页参数有误");
        var query = new Page<Row>(page, size);
        query.setOptimizeCountSql(false);
        return query;
    }

    /** 将 MyBatis-Plus 返回的 records 转为前端一直使用的 items。 */
    public static PageResult from(Page<Row> result) {
        return new PageResult(
                result.getRecords(),
                result.getTotal(),
                (int) result.getCurrent(),
                (int) result.getSize());
    }
}
