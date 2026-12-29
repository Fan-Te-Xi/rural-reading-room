package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.entity.Book;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.mapper.table.AppUserTableMapper;
import cn.shuxiang.room.mapper.table.BookTableMapper;
import cn.shuxiang.room.mapper.table.CopyTableMapper;
import cn.shuxiang.room.mapper.table.MemberTableMapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;

/** CatalogService 对应的数据访问入口。 */
@Repository
public class CatalogMapper {
    /** 停用借阅证时让关联账号的旧登录会话失效。 */
    private final AppUserTableMapper appUserTable;

    /** 查询和保存图书的书目信息。 */
    private final BookTableMapper bookTable;

    /** 管理每册书的馆藏码、入库记录和在架状态。 */
    private final CopyTableMapper copyTable;

    /** 查询和维护读者资料及借阅证。 */
    private final MemberTableMapper memberTable;

    public CatalogMapper(
            AppUserTableMapper appUserTable,
            BookTableMapper bookTable,
            CopyTableMapper copyTable,
            MemberTableMapper memberTable) {
        this.appUserTable = appUserTable;
        this.bookTable = bookTable;
        this.copyTable = copyTable;
        this.memberTable = memberTable;
    }

    /** 用书名、作者、ISBN 或馆藏码搜索书目，可只看有在架复本的书。 */
    public Page<Row> books(Page<Row> page, String term, String category, boolean available) {
        return bookTable.books(page, term, category, available);
    }

    /** 从实际书目中取去重后的分类。 */
    public List<String> categories() {
        return bookTable.categories();
    }

    /** 单条书目和分页列表共用相同的库存统计规则。 */
    public Row findBook(long id) {
        return bookTable.detail(id);
    }

    /** 列出书目下的每一册，供借出弹窗选择。 */
    public List<Copy> copies(long bookId) {
        return copyTable.copies(bookId);
    }

    /** 新增书目。 */
    public int insertBook(Book item) {
        return bookTable.insert(item);
    }

    /** 版本号相符才保存，防止旧页面覆盖最新修改。 */
    public int editBook(Book book) {
        return bookTable.edit(book);
    }

    /** 并发增补时先锁书目，依次生成条码。 */
    public Book lockBook(long id) {
        return bookTable.lockBook(id);
    }

    /** 统计指定书目的馆藏册数。 */
    public long copyCount(long bookId) {
        return copyTable.selectCount(Wrappers.<Copy>lambdaQuery().eq(Copy::getBookId, bookId));
    }

    /** 新增馆藏复本。 */
    public int insertCopy(Copy item) {
        return copyTable.insert(item);
    }

    /** 维修或注销前按主键锁定目标。 */
    public Copy lockCopy(long id) {
        return copyTable.lockCopy(id);
    }

    /** 馆员可将未借出的书改为维修或注销。 */
    public int updateState(long id, String state) {
        return copyTable.updateState(id, state);
    }

    /** 按姓名、借阅证号或电话检索读者，可按借阅证状态筛选。 */
    public Page<Row> members(Page<Row> page, String term, String state, LocalDate today) {
        return memberTable.members(page, term, state, today);
    }

    /** 新增读者档案。 */
    public int insertMember(Member item) {
        return memberTable.insert(item);
    }

    /** 根据读者编号查询档案和借阅情况。 */
    public Row findMember(long id, LocalDate today) {
        return memberTable.detail(id, today);
    }

    /** 修改证号不影响历史借单，借单仍然指向原来的 member_id。 */
    public int editMember(Member member) {
        return memberTable.edit(member);
    }

    /** 停用借阅证时使关联账号的会话失效。 */
    public int invalidateSessions(long id) {
        return appUserTable.update(
                Wrappers.<AppUser>lambdaUpdate()
                        .setIncrBy(AppUser::getAuthVersion, 1)
                        .eq(AppUser::getMemberId, id));
    }
}
