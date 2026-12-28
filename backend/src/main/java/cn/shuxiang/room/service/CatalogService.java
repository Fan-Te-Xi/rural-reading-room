package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.catalog.AddCopiesRequest;
import cn.shuxiang.room.dto.catalog.BookRequest;
import cn.shuxiang.room.dto.catalog.CopyStateRequest;
import cn.shuxiang.room.dto.catalog.MemberRequest;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.repository.CatalogRepository;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.security.Actor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 书目、复本及读者档案管理。由 CatalogController 传入已校验的参数。 */
@Service
public class CatalogService {
    private final Store db;
    private final CatalogRepository repo;

    public CatalogService(CatalogRepository repo, Store db) {
        this.db = db;
        this.repo = repo;
    }

    /** 书目检索、分类筛选与单册详情共用库存统计。 */
    public Store.Page books(String q, String category, boolean available, int page, int size) {
        return repo.books(q, category, available, page, size);
    }

    /** 从已登记的书目中取分类，让检索下拉框和实际库存共用同一份分类。 */
    public List<String> categories() {
        return repo.categories();
    }

    /** 传入的是书目编号。返回书目信息及其所有实物条码，供借书弹窗选定具体一册。 */
    public Row book(long id) {
        return repo.book(id);
    }

    /** 先建书目，再用生成的主键批量入库。任一馆藏码重复时，整次入库回滚。 */
    @Transactional
    public Row addBook(Actor actor, BookRequest input) {
        long id = repo.createBook(input);
        insertCopies(id, input.quantity() == null ? 1 : input.quantity(), "");
        db.audit(actor, "图书入库", input.title());
        return book(id);
    }

    /** 通过 rev 检查书目是否被其他馆员修改，保留已经建立的复本和借阅关联。 */
    @Transactional
    public Row editBook(long id, Actor actor, BookRequest input) {
        repo.updateBook(id, input);
        db.audit(actor, "编辑书目", input.title());
        return book(id);
    }

    /** 为已存在的书目增补实物，并返回更新后的书目详情。 */
    @Transactional
    public Row addCopies(long id, Actor actor, AddCopiesRequest data) {
        repo.lockBook(id);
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
        long index = repo.copyCount(bookId);
        for (int i = 1; i <= quantity; i++) {
            String code =
                    barcode.isEmpty()
                            ? String.format(Locale.ROOT, "TS%05d-%03d", bookId, index + i)
                            : barcode;
            repo.insertCopy(bookId, code);
        }
    }

    /** 修改实物状态前核验当前状态，避免越过归还手续。注销后仍可追溯历史借阅。 */
    @Transactional
    public void state(long id, Actor actor, CopyStateRequest data) {
        Copy copy = repo.lockCopy(id);
        Problem.check(!"ON_LOAN".equals(copy.state()), "借出中的书请先办理归还");
        repo.updateState(id, data.state());
        db.audit(actor, "调整馆藏状态", copy.barcode() + " → " + data.state());
    }

    /** 查询读者档案及未归还数量。 */
    public Store.Page members(String q, String state, int page, int size) {
        return repo.members(q, state, page, size);
    }

    /** 按证号创建读者档案，办证本身不创建登录账号。 */
    @Transactional
    public Row addMember(Actor actor, MemberRequest m) {
        long id = repo.createMember(m);
        db.audit(actor, "读者办证", m.cardNo());
        return repo.member(id);
    }

    /** 按版本修改读者资料与借阅证状态，历史借阅仍关联原读者编号。 */
    @Transactional
    public Row updateMember(long id, Actor actor, MemberRequest m) {
        repo.updateMember(id, m);
        if (!m.active()) repo.invalidateSessions(id);
        db.audit(actor, "编辑读者", m.cardNo());
        return repo.member(id);
    }
}
