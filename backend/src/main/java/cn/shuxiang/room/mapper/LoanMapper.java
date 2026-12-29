package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.entity.Loan;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.entity.RoomSettings;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;
import java.util.Map;

/** LoanService 对应的数据访问入口。 */
@Repository
public class LoanMapper {
    /** 执行本模块的查询和写入。 */
    private final PlusSql sql;

    public LoanMapper(PlusSql sql) {
        this.sql = sql;
    }

    /** 逾期记录按应还日期排序，其余记录按借出时间从新到旧排列。 */
    public Page<Row> loans(
            Page<Row> page, String term, String state, Long memberId, LocalDate today) {
        var query = filter(term, state, memberId, today);
        if ("overdue".equals(state)) query.orderByAsc("l.due_date", "l.id");
        else query.orderByDesc("l.borrowed_at", "l.id");
        page.setRecords(sql.rows("LoanMapper.withDetails", page, query, Map.of("today", today)));
        return page;
    }

    /** 多读一行让服务层判断导出是否超过一万条。 */
    public List<Row> exportRows(String term, String state, Long memberId, LocalDate today) {
        return sql.rows(
                "LoanMapper.withDetails",
                null,
                filter(term, state, memberId, today)
                        .orderByDesc("l.borrowed_at", "l.id")
                        .last("LIMIT 10001"),
                Map.of("today", today));
    }

    /** 全馆共用一套借阅规则，固定读取编号为 1 的记录。 */
    public RoomSettings current() {
        return sql.selectById(RoomSettings.class, 1);
    }

    /** 先锁证再数借单，避免同一个人同时在两个窗口突破借阅上限。 */
    public Member lockMember(String cardNo) {
        return sql.selectOne(
                Member.class,
                Wrappers.<Member>lambdaQuery().eq(Member::getCardNo, cardNo).last("FOR UPDATE"));
    }

    /** 只数未归还的借单。历史借过 20 册、还了 18 册，结果就是 2。 */
    public long activeCount(long memberId) {
        return sql.selectCount(
                Loan.class,
                Wrappers.<Loan>lambdaQuery()
                        .eq(Loan::getMemberId, memberId)
                        .isNull(Loan::getReturnedAt));
    }

    /** 借出前按条码锁定实物。同一册书的第二个请求必须等第一个事务结束。 */
    public Copy lockByBarcode(String barcode) {
        return sql.selectOne(
                Copy.class,
                Wrappers.<Copy>lambdaQuery().eq(Copy::getBarcode, barcode).last("FOR UPDATE"));
    }

    /** 只有在架的书能改成在借，返回值是实际改动的行数。 */
    public int lendCopy(long id) {
        return sql.update(
                Copy.class,
                Wrappers.<Copy>lambdaUpdate()
                        .set(Copy::getState, "ON_LOAN")
                        .eq(Copy::getId, id)
                        .eq(Copy::getState, "AVAILABLE"));
    }

    /** 新增借阅单。 */
    public int insertLoan(Loan item) {
        return sql.insert(item);
    }

    /** 查询一张借阅单及其书名、馆藏码和读者信息。 */
    public Row detail(long id, LocalDate today) {
        return sql
                .rows(
                        "LoanMapper.withDetails",
                        null,
                        Wrappers.<Loan>query().eq("l.id", id),
                        Map.of("today", today))
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** 应还日当天仍能按时归还。 */
    public long overdueCount(long memberId, LocalDate today) {
        return sql.selectCount(
                Loan.class,
                Wrappers.<Loan>lambdaQuery()
                        .eq(Loan::getMemberId, memberId)
                        .isNull(Loan::getReturnedAt)
                        .lt(Loan::getDueDate, today));
    }

    /** 续借与归还都先锁同一张借单，避免两个窗口同时修改。 */
    public Loan lockLoan(long id) {
        return sql.selectOne(
                Loan.class, Wrappers.<Loan>lambdaQuery().eq(Loan::getId, id).last("FOR UPDATE"));
    }

    /** 保留 copy_id 追踪历史，只释放唯一占用键 open_copy_id，下一位读者才能借走这一册。 */
    public int close(long id, long actorId, LocalDateTime now) {
        return sql.update(
                Loan.class,
                Wrappers.<Loan>lambdaUpdate()
                        .set(Loan::getReturnedAt, now)
                        .set(Loan::getReceivedBy, actorId)
                        .set(Loan::getOpenCopyId, null)
                        .eq(Loan::getId, id)
                        .isNull(Loan::getReturnedAt));
    }

    /** 成功归还后重新上架。 */
    public int releaseCopy(long id) {
        return sql.update(
                Copy.class,
                Wrappers.<Copy>lambdaUpdate()
                        .set(Copy::getState, "AVAILABLE")
                        .eq(Copy::getId, id)
                        .eq(Copy::getState, "ON_LOAN"));
    }

    /** 按读者编号查找档案。 */
    public Member findMember(long id) {
        return sql.selectById(Member.class, id);
    }

    /** 要求页面的续借次数与数据库相同，防止连续点击造成重复续借。 */
    public int extend(long id, int renewed, LocalDate dueDate) {
        return sql.update(
                Loan.class,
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
}
