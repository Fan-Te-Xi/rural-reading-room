package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.entity.Book;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.entity.Member;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;
import java.util.Map;

/** CatalogService 对应的数据访问入口。 */
@Repository
public class CatalogMapper {
    /** 执行本模块的查询和写入。 */
    private final PlusSql sql;

    public CatalogMapper(PlusSql sql) {
        this.sql = sql;
    }

    /** 用书名、作者、ISBN 或馆藏码搜索书目，可只看有在架复本的书。 */
    public Page<Row> books(Page<Row> page, String term, String category, boolean available) {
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
        page.setRecords(sql.rows("CatalogMapper.withInventory", page, query, Map.of()));
        return page;
    }

    /** 从实际书目中取去重后的分类。 */
    public List<String> categories() {
        return sql
                .selectList(
                        Book.class,
                        Wrappers.<Book>lambdaQuery()
                                .select(Book::getCategory)
                                .groupBy(Book::getCategory)
                                .orderByAsc(Book::getCategory))
                .stream()
                .map(Book::getCategory)
                .toList();
    }

    /** 单条书目和分页列表共用相同的库存统计规则。 */
    public Row findBook(long id) {
        return sql
                .rows(
                        "CatalogMapper.withInventory",
                        null,
                        Wrappers.<Book>query().eq("b.id", id),
                        Map.of())
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** 列出书目下的每一册，供借出弹窗选择。 */
    public List<Copy> copies(long bookId) {
        return sql.selectList(
                Copy.class,
                Wrappers.<Copy>lambdaQuery().eq(Copy::getBookId, bookId).orderByAsc(Copy::getId));
    }

    /** 新增书目。 */
    public int insertBook(Book item) {
        return sql.insert(item);
    }

    /** 版本号相符才保存，防止旧页面覆盖最新修改。 */
    public int editBook(Book book) {
        return sql.update(
                Book.class,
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

    /** 并发增补时先锁书目，依次生成条码。 */
    public Book lockBook(long id) {
        return sql.selectOne(
                Book.class, Wrappers.<Book>lambdaQuery().eq(Book::getId, id).last("FOR UPDATE"));
    }

    /** 统计指定书目的馆藏册数。 */
    public long copyCount(long bookId) {
        return sql.selectCount(
                Copy.class, Wrappers.<Copy>lambdaQuery().eq(Copy::getBookId, bookId));
    }

    /** 新增馆藏复本。 */
    public int insertCopy(Copy item) {
        return sql.insert(item);
    }

    /** 维修或注销前按主键锁定目标。 */
    public Copy lockCopy(long id) {
        return sql.selectOne(
                Copy.class, Wrappers.<Copy>lambdaQuery().eq(Copy::getId, id).last("FOR UPDATE"));
    }

    /** 馆员可将未借出的书改为维修或注销。 */
    public int updateState(long id, String state) {
        return sql.update(
                Copy.class,
                Wrappers.<Copy>lambdaUpdate()
                        .set(Copy::getState, state)
                        .eq(Copy::getId, id)
                        .ne(Copy::getState, "ON_LOAN"));
    }

    /** 按姓名、借阅证号或电话检索读者，可按借阅证状态筛选。 */
    public Page<Row> members(Page<Row> page, String term, String state, LocalDate today) {
        var query =
                Wrappers.<Member>query()
                        .apply(
                                "(lower(m.name) like {0} escape '!' or lower(m.card_no) like {0}"
                                        + " escape '!' or m.phone like {0} escape '!')",
                                term)
                        .eq(!"all".equals(state), "m.active", "active".equals(state))
                        .orderByDesc("m.id");
        page.setRecords(sql.rows("CatalogMapper.withLoans", page, query, Map.of("today", today)));
        return page;
    }

    /** 新增读者档案。 */
    public int insertMember(Member item) {
        return sql.insert(item);
    }

    /** 根据读者编号查询档案和借阅情况。 */
    public Row findMember(long id, LocalDate today) {
        return sql
                .rows(
                        "CatalogMapper.withLoans",
                        null,
                        Wrappers.<Member>query().eq("m.id", id),
                        Map.of("today", today))
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** 修改证号不影响历史借单，借单仍然指向原来的 member_id。 */
    public int editMember(Member member) {
        return sql.update(
                Member.class,
                Wrappers.<Member>lambdaUpdate()
                        .set(Member::getName, member.getName())
                        .set(Member::getCardNo, member.getCardNo())
                        .set(Member::getPhone, member.getPhone())
                        .set(Member::getVillage, member.getVillage())
                        .set(Member::getActive, member.getActive())
                        .setIncrBy(Member::getRev, 1)
                        .eq(Member::getId, member.getId())
                        .eq(Member::getRev, member.getRev()));
    }

    /** 停用借阅证时使关联账号的会话失效。 */
    public int invalidateSessions(long id) {
        return sql.update(
                AppUser.class,
                Wrappers.<AppUser>lambdaUpdate()
                        .setIncrBy(AppUser::getAuthVersion, 1)
                        .eq(AppUser::getMemberId, id));
    }
}
