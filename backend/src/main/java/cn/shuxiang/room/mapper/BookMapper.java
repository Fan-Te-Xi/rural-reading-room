package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Book;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 书目映射。一条书目可对应多册实物，列表按书目汇总库存。 */
public interface BookMapper extends BaseMapper<Book> {

    /** 查询书目及其馆藏总数、在架数和在借数的 SQL。 */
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
    default List<String> categories() {
        return selectList(
                        Wrappers.<Book>lambdaQuery()
                                .select(Book::getCategory)
                                .groupBy(Book::getCategory)
                                .orderByAsc(Book::getCategory))
                .stream()
                .map(Book::getCategory)
                .toList();
    }

    /** 显示书目及库存汇总。 */
    @Select(BOOKS + " where b.id=#{id}")
    Row detail(long id);

    /** 并发增补时先锁书目，依次生成条码。 */
    default Book lockBook(long id) {
        return selectOne(Wrappers.<Book>lambdaQuery().eq(Book::getId, id).last("FOR UPDATE"));
    }

    /** 版本号相符才保存，防止旧页面覆盖最新修改。 */
    default int edit(Book book) {
        return update(
                Wrappers.<Book>lambdaUpdate()
                        .set(Book::getTitle, book.getTitle())
                        .set(Book::getAuthor, book.getAuthor())
                        .set(Book::getIsbn, book.getIsbn())
                        .set(Book::getPublisher, book.getPublisher())
                        .set(Book::getCategory, book.getCategory())
                        .set(Book::getShelf, book.getShelf())
                        .setIncrBy(Book::getRev, 1)
                        .eq(Book::getId, book.getId())
                        .eq(Book::getRev, book.getRev()));
    }
}
