package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.catalog.AddCopiesRequest;
import cn.shuxiang.room.dto.catalog.BookRequest;
import cn.shuxiang.room.dto.catalog.CopyStateRequest;
import cn.shuxiang.room.dto.catalog.MemberRequest;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.entity.Book;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.AuthMapper;
import cn.shuxiang.room.mapper.BookMapper;
import cn.shuxiang.room.mapper.CopyMapper;
import cn.shuxiang.room.mapper.MemberMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.CatalogService;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 书目、复本及读者档案管理。由 CatalogController 传入已校验的参数。 */
@Service
public class CatalogServiceImpl implements CatalogService {
    /** 停用借阅证时让关联账号的旧登录会话失效。 */
    private final AuthMapper users;

    /** 查询和保存图书的书目信息。 */
    private final BookMapper bookMapper;

    /** 管理每册书的馆藏码、入库记录和在架状态。 */
    private final CopyMapper copyMapper;

    /** 查询和维护读者资料及借阅证。 */
    private final MemberMapper memberMapper;

    /** 获取入库和办证时间并记录操作日志。 */
    private final RoomSupport db;

    public CatalogServiceImpl(
            AuthMapper users,
            BookMapper bookMapper,
            CopyMapper copyMapper,
            MemberMapper memberMapper,
            RoomSupport db) {
        this.users = users;

        this.bookMapper = bookMapper;
        this.copyMapper = copyMapper;
        this.memberMapper = memberMapper;
        this.db = db;
    }

    /** 书目检索、分类筛选与单册详情共用库存统计。 */
    @Override
    public PageResult books(String q, String category, boolean available, int page, int size) {
        return PageResult.from(
                bookMapper.books(
                        PageResult.request(page, size),
                        RoomSupport.search(q),
                        category,
                        available));
    }

    /** 从已登记的书目中取分类，让检索下拉框和实际库存共用同一份分类。 */
    @Override
    public List<String> categories() {
        return bookMapper.categories();
    }

    /** 传入的是书目编号。返回书目信息及其所有实物条码，供借书弹窗选定具体一册。 */
    @Override
    public Row book(long id) {
        Row result = Problem.require(bookMapper.detail(id));
        result.put("copies", copyMapper.copies(id));
        return result;
    }

    /** 先建书目，再用生成的主键批量入库。任一馆藏码重复时，整次入库回滚。 */
    @Transactional
    @Override
    public Row addBook(Actor actor, BookRequest input) {
        Book book = bookFrom(input);
        book.setCreatedAt(db.now());
        Problem.changed(bookMapper.insert(book));
        long id = book.getId();
        insertCopies(id, input.quantity() == null ? 1 : input.quantity(), "");
        db.audit(actor, "图书入库", input.title());
        return book(id);
    }

    /** 通过 rev 检查书目是否被其他馆员修改，保留已经建立的复本和借阅关联。 */
    @Transactional
    @Override
    public Row editBook(long id, Actor actor, BookRequest input) {
        Book book = bookFrom(input);
        book.setId(id);
        book.setRev(input.rev());
        Problem.changed(bookMapper.edit(book));
        db.audit(actor, "编辑书目", input.title());
        return book(id);
    }

    /** 为已存在的书目增补实物，并返回更新后的书目详情。 */
    @Transactional
    @Override
    public Row addCopies(long id, Actor actor, AddCopiesRequest data) {
        Problem.require(bookMapper.lockBook(id));
        insertCopies(id, data.quantity(), Text.clean(data.barcode()).toUpperCase(Locale.ROOT));
        db.audit(actor, "新增馆藏", "书目 #" + id + "，" + data.quantity() + " 册");
        return book(id);
    }

    /** 逐册生成独立馆藏码。数据库唯一约束拦截重复扫码或自定义编号冲突。 */
    private void insertCopies(long bookId, int quantity, String barcode) {
        if (!barcode.isEmpty()) {
            Problem.check(
                    quantity == 1 && barcode.matches("[A-Z0-9_-]{2,40}"),
                    "自定义馆藏码时请每次录入一册，限 2–40 位英文、数字、短横线或下划线");
            Problem.check(!barcode.matches("TS\\d+-\\d+"), "TS 加编号为系统保留格式，请换一个馆藏码");
        }
        // 统计时包含已注销的复本，下一册继续递增，避免重复使用历史馆藏码。
        long index =
                copyMapper.selectCount(Wrappers.<Copy>lambdaQuery().eq(Copy::getBookId, bookId));
        for (int i = 1; i <= quantity; i++) {
            String code =
                    barcode.isEmpty()
                            ? String.format(Locale.ROOT, "TS%05d-%03d", bookId, index + i)
                            : barcode;
            Copy item = new Copy();
            item.setBookId(bookId);
            item.setBarcode(code);
            item.setCreatedAt(db.now());
            Problem.changed(copyMapper.insert(item));
        }
    }

    /** 修改实物状态前核验当前状态，避免越过归还手续。注销后仍可追溯历史借阅。 */
    @Transactional
    @Override
    public void state(long id, Actor actor, CopyStateRequest data) {
        Copy copy = Problem.require(copyMapper.lockCopy(id));
        Problem.check(!"ON_LOAN".equals(copy.getState()), "借出中的书请先办理归还");
        Problem.changed(copyMapper.updateState(id, data.state()));
        db.audit(actor, "调整馆藏状态", copy.getBarcode() + " → " + data.state());
    }

    /** 查询读者档案及未归还数量。 */
    @Override
    public PageResult members(String q, String state, int page, int size) {
        Problem.check(Set.of("active", "disabled", "all").contains(state), "未知读者状态");
        return PageResult.from(
                memberMapper.members(
                        PageResult.request(page, size), RoomSupport.search(q), state, db.today()));
    }

    /** 按证号创建读者档案，办证本身不创建登录账号。 */
    @Transactional
    @Override
    public Row addMember(Actor actor, MemberRequest m) {
        Member reader = readerFrom(m);
        reader.setJoinedOn(db.today());
        Problem.changed(memberMapper.insert(reader));
        long id = reader.getId();
        db.audit(actor, "读者办证", m.cardNo());
        return Problem.require(memberMapper.detail(id, db.today()));
    }

    /** 按版本修改读者资料与借阅证状态，历史借阅仍关联原读者编号。 */
    @Transactional
    @Override
    public Row updateMember(long id, Actor actor, MemberRequest m) {
        Member reader = readerFrom(m);
        reader.setId(id);
        reader.setRev(m.rev());
        Problem.changed(memberMapper.edit(reader));
        // 停用借阅证时同步作废关联账号的旧会话。
        if (!m.active())
            users.update(
                    Wrappers.<AppUser>lambdaUpdate()
                            .setIncrBy(AppUser::getAuthVersion, 1)
                            .eq(AppUser::getMemberId, id));
        db.audit(actor, "编辑读者", m.cardNo());
        return Problem.require(memberMapper.detail(id, db.today()));
    }

    /** 只接收允许编辑的字段，主键、入库时间和版本由各业务方法单独控制。 */
    private Book bookFrom(BookRequest input) {
        Book book = new Book();
        book.setTitle(input.title().strip());
        book.setAuthor(input.author().strip());
        book.setIsbn(input.normalizedIsbn());
        book.setPublisher(Text.clean(input.publisher()));
        book.setCategory(input.category().strip());
        book.setShelf(input.shelf().strip());
        return book;
    }

    /** 证号统一转大写，保证办证和借书使用同一个格式。 */
    private Member readerFrom(MemberRequest m) {
        Member reader = new Member();
        reader.setName(m.name().strip());
        reader.setCardNo(m.cardNo().toUpperCase(Locale.ROOT));
        reader.setPhone(Text.clean(m.phone()));
        reader.setVillage(Text.clean(m.village()));
        reader.setActive(m.active());
        return reader;
    }
}
