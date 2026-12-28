package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;

import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 工作台统计的数据库映射。参数按名称绑定，由编译器保留方法参数名。 */
public interface DashboardMapper {
    /** 取最近四场活动。 */
    @Select(
            ReadingEventMapper.DETAILS
                    + """
 where e.state='PUBLISHED' and e.ends_at>#{now} order by e.starts_at,e.id limit 4
""")
    List<Row> agenda(LocalDateTime now);

    /** 取近三十天热门书目。 */
    @Select(
            """
select b.id,b.title,b.category,b.author,count(*) as times
                        from loan l join copy c on c.id=l.copy_id join book b on b.id=c.book_id
                        where l.borrowed_at>=#{start} group by b.id,b.title,b.category,b.author
                        order by times desc,b.id limit 5
""")
    List<Row> popular(LocalDateTime start);

    /** 按应还日列出五条提醒。 */
    @Select(
            LoanMapper.DETAILS
                    + """
 where l.returned_at is null and l.due_date<=#{until} order by l.due_date,l.id limit 5
""")
    List<Row> reminders(LocalDate today, LocalDate until);

    /** 按天汇总借还数量。 */
    @Select(
            """
select cast(borrowed_at as date) as day_key,count(*) as total from loan where borrowed_at>=#{start} and borrowed_at<#{end} group by cast(borrowed_at as date)
""")
    List<Row> borrowedTrend(LocalDateTime start, LocalDateTime end);

    /** 按天汇总借还数量。 */
    @Select(
            """
select cast(returned_at as date) as day_key,count(*) as total from loan where returned_at>=#{start} and returned_at<#{end} group by cast(returned_at as date)
""")
    List<Row> returnedTrend(LocalDateTime start, LocalDateTime end);
}
