package cn.shuxiang.room.dto;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.exception.Problem;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

/**
 * 向前端返回一页查询结果和分页信息。
 *
 * @param items 当前页实际查到的数据，最后一页可能少于 size 条
 * @param total 所有符合筛选条件的记录总数，用来计算总页数
 * @param page 当前返回的是第几页，第一页的页码为 1
 * @param size 请求的每页记录数，允许 1 至 100 条
 */
public record PageResult(
        // 当前页的记录列表。
        List<Row> items,

        // 符合查询条件的总记录数。
        long total,

        // 当前页码，从 1 开始。
        int page,

        // 每页最多显示的记录数。
        int size) {
    /** 校验分页参数并保留完整的计数条件，避免联查时算错总数。 */
    public static Page<Row> request(int page, int size) {
        return typedRequest(page, size);
    }

    /** 实体分页和联查分页使用相同的参数限制。 */
    public static <T> Page<T> typedRequest(int page, int size) {
        Problem.check(page > 0 && page <= 1_000_000 && size > 0 && size <= 100, "分页参数有误");
        var query = new Page<T>(page, size);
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
