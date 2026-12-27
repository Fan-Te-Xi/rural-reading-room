package cn.shuxiang.room.controller;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.catalog.AddCopiesRequest;
import cn.shuxiang.room.dto.catalog.BookRequest;
import cn.shuxiang.room.dto.catalog.CopyStateRequest;
import cn.shuxiang.room.dto.catalog.MemberRequest;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.CatalogService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 维护书目、实物复本和借阅证。book 描述一种书，copy 的每一行代表一册可以独立流通的实物。 */
@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogService service;

    public CatalogController(CatalogService service) {
        this.service = service;
    }

    /** 按关键词、类别和可借条件分页检索。先按书目汇总复本，再返回数量，避免把同名的每一册都列为书目。 */
    @GetMapping("/books")
    @PreAuthorize("hasAuthority('book.read')")
    public Store.Page books(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String category,
            @RequestParam(defaultValue = "false") boolean available,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.books(q, category, available, page, size);
    }

    /** 从已有书目中提取类别，供列表筛选和录入时选择。 */
    @GetMapping("/books/categories")
    @PreAuthorize("hasAuthority('book.read')")
    public List<String> categories() {
        return service.categories();
    }

    /** 按书目编号返回详情和各册馆藏码，借出弹窗据此选择具体实物。 */
    @GetMapping("/books/{id}")
    @PreAuthorize("hasAuthority('book.read')")
    public Row book(@PathVariable long id) {
        return service.book(id);
    }

    /** 先建书目，再用生成的主键批量入库。任一馆藏码重复时，整次入库回滚。 */
    @PostMapping("/books")
    @PreAuthorize("hasAuthority('book.edit')")
    public Row addBook(
            @AuthenticationPrincipal Actor actor, @Valid @RequestBody BookRequest input) {
        return service.addBook(actor, input);
    }

    /** 通过 rev 检查书目是否被其他馆员修改，保留已经建立的复本和借阅关联。 */
    @PutMapping("/books/{id}")
    @PreAuthorize("hasAuthority('book.edit')")
    public Row editBook(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody BookRequest input) {
        return service.editBook(id, actor, input);
    }

    /** 为已存在的书目增补实物，并返回更新后的书目详情。 */
    @PostMapping("/books/{id}/copies")
    @PreAuthorize("hasAuthority('book.edit')")
    public Row addCopies(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody AddCopiesRequest data) {
        return service.addCopies(id, actor, data);
    }

    /** 修改实物状态前核验当前状态，避免越过归还手续。注销后仍可追溯历史借阅。 */
    @PutMapping("/copies/{id}/state")
    @PreAuthorize("hasAuthority('book.edit')")
    public void state(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody CopyStateRequest data) {
        service.state(id, actor, data);
    }

    /** 分页查找读者并统计未还和逾期册数，供档案列表和借书弹窗判断可借资格。 */
    @GetMapping("/members")
    @PreAuthorize("hasAuthority('member.read')")
    public Store.Page members(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.members(q, state, page, size);
    }

    /** 按证号创建读者档案，办证本身不创建登录账号。 */
    @PostMapping("/members")
    @PreAuthorize("hasAuthority('member.edit')")
    public Row addMember(
            @AuthenticationPrincipal Actor actor, @Valid @RequestBody MemberRequest m) {
        return service.addMember(actor, m);
    }

    /** 按版本修改读者资料与借阅证状态，历史借阅仍关联原读者编号。 */
    @PutMapping("/members/{id}")
    @PreAuthorize("hasAuthority('member.edit')")
    public Row updateMember(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody MemberRequest m) {
        return service.updateMember(id, actor, m);
    }
}
