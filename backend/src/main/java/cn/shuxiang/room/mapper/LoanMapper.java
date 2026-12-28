package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Loan;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 借阅映射层。继承 {@code BaseMapper<Loan>} 后可以直接调用 insert 写入一张借单。联查、加锁和带条件的更新在这里单独定义。 */
public interface LoanMapper extends BaseMapper<Loan> {

    // 逾期由应还日和今天比较得出，无需每天修改数据库里的状态。
    String DETAILS =
            """
            select l.id,l.copy_id,l.member_id,l.borrowed_at,l.due_date,l.renewed,l.returned_at,
                    c.barcode,b.id as book_id,b.title,b.author,b.category,b.shelf,m.card_no,m.name,
                    case when l.returned_at is not null then 'RETURNED'
                    when #{today} > l.due_date then 'OVERDUE' else 'BORROWED' end as state
                from loan l join copy c on c.id=l.copy_id join book b on b.id=c.book_id
                    join member m on m.id=l.member_id
            """;

    /** 台账与导出共用筛选条件。#{term} 是绑定参数，关键词不会改变 SQL 的结构。 */
    String FILTER =
            """
where (lower(c.barcode) like #{term} escape '!' or lower(b.title) like #{term} escape '!'
    or lower(m.card_no) like #{term} escape '!' or lower(m.name) like #{term} escape '!')
<if test="memberId != null"> and l.member_id=#{memberId} </if>
<if test="state == 'active'"> and l.returned_at is null </if>
<if test="state == 'returned'"> and l.returned_at is not null </if>
<if test="state == 'overdue'"> and l.returned_at is null and l.due_date &lt; #{today} </if>
<if test="state == 'due'"> and l.returned_at is null and l.due_date=#{today} </if>
""";

    /** 分页插件从第一个参数取页码。逾期台账优先展示最早到期的书。 */
    @Select(
            "<script>"
                    + DETAILS
                    + FILTER
                    + """
                      <choose>
                        <when test="state == 'overdue'"> order by l.due_date,l.id </when>
                        <otherwise> order by l.borrowed_at desc,l.id desc </otherwise>
                      </choose>
                      </script>
                      """)
    Page<Row> loans(Page<Row> page, String term, String state, Long memberId, LocalDate today);

    /** 多读一行让业务层判断导出是否超过一万条。 */
    @Select(
            "<script>"
                    + DETAILS
                    + FILTER
                    + " order by l.borrowed_at desc,l.id desc limit 10001</script>")
    List<Row> exportRows(String term, String state, Long memberId, LocalDate today);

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

    /** 新建借单后联查书名、条码和读者姓名，前端可以直接显示。 */
    @Select(DETAILS + " where l.id=#{id}")
    Row detail(@Param("id") long id, @Param("today") LocalDate today);
}
