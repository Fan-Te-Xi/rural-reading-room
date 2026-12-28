package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Book;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/** 书目映射。一条书目可对应多册实物，列表按书目汇总库存。 */
public interface BookMapper extends BaseMapper<Book> {

    String BOOKS =
            """
        select b.*,coalesce(inventory.total,0) as total,coalesce(inventory.available,0) as available,
    coalesce(inventory.on_loan,0) as on_loan from book b
left join (select book_id,count(*) as total,
    sum(case when state='AVAILABLE' then 1 else 0 end) as available,
    sum(case when state='ON_LOAN' then 1 else 0 end) as on_loan
    from copy where state<>'RETIRED' group by book_id) inventory on inventory.book_id=b.id
""";

    /** 书名、作者、ISBN 或任意一册的条码都能找到书目。 */
    @Select(
            BOOKS
                    + """
where (lower(b.title) like #{term} escape '!' or lower(b.author) like #{term} escape '!'
or lower(b.isbn) like #{term} escape '!' or exists
(select 1 from copy c where c.book_id=b.id and lower(c.barcode) like #{term} escape '!'))
and (#{category}='' or b.category=#{category}) and (#{available}=false or inventory.available>0)
order by b.id desc
""")
    Page<Row> books(Page<Row> page, String term, String category, boolean available);

    /** 从实际书目中取去重后的分类。 */
    @Select("select distinct category from book order by category")
    List<String> categories();

    /** 显示书目及库存汇总。 */
    @Select(BOOKS + " where b.id=#{id}")
    Row detail(long id);

    /** 并发增补时先锁书目，依次生成条码。 */
    @Select("select * from book where id=#{id} for update")
    Book lockBook(long id);

    /** 版本号相符才保存，防止旧页面覆盖最新修改。 */
    @Update(
            """
            update book set title=#{title},author=#{author},isbn=#{isbn},publisher=#{publisher},
            category=#{category},shelf=#{shelf},rev=rev+1 where id=#{id} and rev=#{rev}
            """)
    int edit(Book book);
}
