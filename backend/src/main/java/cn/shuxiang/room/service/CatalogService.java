package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.catalog.AddCopiesRequest;
import cn.shuxiang.room.dto.catalog.BookRequest;
import cn.shuxiang.room.dto.catalog.CopyStateRequest;
import cn.shuxiang.room.dto.catalog.MemberRequest;
import cn.shuxiang.room.security.Actor;

import java.util.*;

/** 馆藏与读者业务接口。控制器依赖此接口，具体步骤和事务见 {@link cn.shuxiang.room.service.impl.CatalogServiceImpl}。 */
public interface CatalogService {
    /** 书目检索、分类筛选与单册详情共用库存统计。 */
    PageResult books(String q, String category, boolean available, int page, int size);

    /** 从已登记的书目中取分类，让检索下拉框和实际库存共用同一份分类。 */
    List<String> categories();

    /** 传入的是书目编号。返回书目信息及其所有实物条码，供借书弹窗选定具体一册。 */
    Row book(long id);

    /** 先建书目，再用生成的主键批量入库。任一馆藏码重复时，整次入库回滚。 */
    Row addBook(Actor actor, BookRequest input);

    /** 通过 rev 检查书目是否被其他馆员修改，保留已经建立的复本和借阅关联。 */
    Row editBook(long id, Actor actor, BookRequest input);

    /** 为已存在的书目增补实物，并返回更新后的书目详情。 */
    Row addCopies(long id, Actor actor, AddCopiesRequest data);

    /** 修改实物状态前核验当前状态，避免越过归还手续。注销后仍可追溯历史借阅。 */
    void state(long id, Actor actor, CopyStateRequest data);

    /** 查询读者档案及未归还数量。 */
    PageResult members(String q, String state, int page, int size);

    /** 按证号创建读者档案，办证本身不创建登录账号。 */
    Row addMember(Actor actor, MemberRequest m);

    /** 按版本修改读者资料与借阅证状态，历史借阅仍关联原读者编号。 */
    Row updateMember(long id, Actor actor, MemberRequest m);
}
