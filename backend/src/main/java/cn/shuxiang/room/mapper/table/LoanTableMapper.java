package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Loan;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 管理借阅单，使用 MyBatis-Plus 筛选借还记录并统计每日借还册数。 */
public interface LoanTableMapper extends BaseMapper<Loan> {
    /** 续借与归还都先锁同一张借单，避免两个窗口同时修改。 */
    default Loan lockLoan(long id) {
        return selectOne(Wrappers.<Loan>lambdaQuery().eq(Loan::getId, id).last("FOR UPDATE"));
    }

    /** 只数未归还的借单。历史借过 20 册、还了 18 册，结果就是 2。 */
    default long activeCount(long memberId) {
        return selectCount(
                Wrappers.<Loan>lambdaQuery()
                        .eq(Loan::getMemberId, memberId)
                        .isNull(Loan::getReturnedAt));
    }

    /** 应还日当天仍能按时归还。 */
    default long overdueCount(long memberId, LocalDate today) {
        return selectCount(
                Wrappers.<Loan>lambdaQuery()
                        .eq(Loan::getMemberId, memberId)
                        .isNull(Loan::getReturnedAt)
                        .lt(Loan::getDueDate, today));
    }

    /** 保留 copy_id 追踪历史，只释放唯一占用键 open_copy_id，下一位读者才能借走这一册。 */
    default int close(long id, long actorId, LocalDateTime now) {
        return update(
                Wrappers.<Loan>lambdaUpdate()
                        .set(Loan::getReturnedAt, now)
                        .set(Loan::getReceivedBy, actorId)
                        .set(Loan::getOpenCopyId, null)
                        .eq(Loan::getId, id)
                        .isNull(Loan::getReturnedAt));
    }

    /** 要求页面的续借次数与数据库相同，防止连续点击造成重复续借。 */
    default int extend(long id, int renewed, LocalDate dueDate) {
        return update(
                Wrappers.<Loan>lambdaUpdate()
                        .set(Loan::getDueDate, dueDate)
                        .setIncrBy(Loan::getRenewed, 1)
                        .eq(Loan::getId, id)
                        .eq(Loan::getRenewed, renewed)
                        .isNull(Loan::getReturnedAt));
    }

    /** 借阅列表和导出使用相同的读者、状态和关键词条件。 */
    private QueryWrapper<Loan> filter(String term, String state, Long memberId, LocalDate today) {
        var query =
                Wrappers.<Loan>query()
                        .apply(
                                "(lower(c.barcode) like {0} escape '!' or lower(b.title) like {0}"
                                        + " escape '!' or lower(m.card_no) like {0} escape '!' or"
                                        + " lower(m.name) like {0} escape '!')",
                                term)
                        .eq(memberId != null, "l.member_id", memberId);
        switch (state) {
            case "active" -> query.isNull("l.returned_at");
            case "returned" -> query.isNotNull("l.returned_at");
            case "overdue" -> query.isNull("l.returned_at").lt("l.due_date", today);
            case "due" -> query.isNull("l.returned_at").eq("l.due_date", today);
            case "all" -> {}
            default -> throw new IllegalArgumentException("未知借阅状态");
        }
        return query;
    }

    /** 逾期记录按应还日期排序，其余记录按借出时间从新到旧排列。 */
    default Page<Row> loans(
            Page<Row> page, String term, String state, Long memberId, LocalDate today) {
        var query = filter(term, state, memberId, today);
        if ("overdue".equals(state)) query.orderByAsc("l.due_date", "l.id");
        else query.orderByDesc("l.borrowed_at", "l.id");
        page.setRecords(withDetails(page, today, query));
        return page;
    }

    /** 多读一行让服务层判断导出是否超过一万条。 */
    default List<Row> exportRows(String term, String state, Long memberId, LocalDate today) {
        return withDetails(
                null,
                today,
                filter(term, state, memberId, today)
                        .orderByDesc("l.borrowed_at", "l.id")
                        .last("LIMIT 10001"));
    }

    /** 查询一张借阅单及其书名、馆藏码和读者信息。 */
    default Row detail(long id, LocalDate today) {
        return withDetails(null, today, Wrappers.<Loan>query().eq("l.id", id)).stream()
                .findFirst()
                .orElse(null);
    }

    /** 取最早需要归还的五张未还借阅单。 */
    default List<Row> reminders(LocalDate today, LocalDate until) {
        return withDetails(
                null,
                today,
                Wrappers.<Loan>query()
                        .isNull("l.returned_at")
                        .le("l.due_date", until)
                        .orderByAsc("l.due_date", "l.id")
                        .last("LIMIT 5"));
    }

    /** 借阅列表、详情、到期提醒和导出共用同一组联查字段。 */
    List<Row> withDetails(
            Page<Row> page,
            @Param("today") LocalDate today,
            @Param(Constants.WRAPPER) QueryWrapper<Loan> query);

    /** 按日期汇总借出或归还册数，统计区间包含开始时间，不包含结束时间。 */
    default List<Row> dailyTrend(boolean borrowed, LocalDateTime start, LocalDateTime end) {
        String column = borrowed ? "borrowed_at" : "returned_at";
        String day = borrowed ? "CAST(borrowed_at AS DATE)" : "CAST(returned_at AS DATE)";
        var query =
                Wrappers.<Loan>query()
                        .select(day + " AS day_key", "COUNT(*) AS total")
                        .ge(column, start)
                        .lt(column, end)
                        .groupBy(day);
        return selectMaps(query).stream().map(Row::fromMap).toList();
    }
}
