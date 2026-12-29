package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Book;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** 管理书目，查询库存和热门书籍。 */
public interface BookTableMapper extends BaseMapper<Book> {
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

    /** 用书名、作者、ISBN 或馆藏码搜索书目，可只看有在架复本的书。 */
    default Page<Row> books(Page<Row> page, String term, String category, boolean available) {
        var query =
                Wrappers.<Book>query()
                        .and(
                                q ->
                                        q.apply(
                                                        "lower(b.title) like {0} escape '!' or"
                                                            + " lower(b.author) like {0} escape '!'"
                                                            + " or lower(b.isbn) like {0} escape"
                                                            + " '!'",
                                                        term)
                                                .or()
                                                .exists(
                                                        "select 1 from copy c where c.book_id=b.id"
                                                                + " and lower(c.barcode) like {0}"
                                                                + " escape '!'",
                                                        term))
                        .eq(!category.isEmpty(), "b.category", category)
                        .gt(available, "inventory.available", 0)
                        .orderByDesc("b.id");
        page.setRecords(withInventory(page, query));
        return page;
    }

    /** 单条书目和分页列表共用相同的库存统计规则。 */
    default Row detail(long id) {
        return withInventory(null, Wrappers.<Book>query().eq("b.id", id)).stream()
                .findFirst()
                .orElse(null);
    }

    /** 汇总每种书的馆藏册数、在架册数和在借册数。 */
    List<Row> withInventory(Page<Row> page, @Param(Constants.WRAPPER) QueryWrapper<Book> query);

    /** 按借出次数取指定日期以来最热门的五种书。 */
    default List<Row> popular(LocalDateTime start) {
        return borrowRanking(
                Wrappers.<Book>query()
                        .ge("l.borrowed_at", start)
                        .groupBy("b.id", "b.title", "b.category", "b.author")
                        .orderByDesc("times")
                        .orderByAsc("b.id")
                        .last("LIMIT 5"));
    }

    /** 按书目汇总各册的借阅次数。 */
    List<Row> borrowRanking(@Param(Constants.WRAPPER) QueryWrapper<Book> query);
}
