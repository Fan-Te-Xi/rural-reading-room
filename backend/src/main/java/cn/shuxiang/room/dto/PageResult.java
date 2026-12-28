package cn.shuxiang.room.dto;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.exception.Problem;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

/** 向前端返回当前页数据、总条数、页码和每页条数。 */
public record PageResult(List<Row> items, long total, int page, int size) {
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
