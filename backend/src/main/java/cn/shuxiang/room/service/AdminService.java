package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.admin.AccountRequest;
import cn.shuxiang.room.dto.admin.RoleRequest;
import cn.shuxiang.room.dto.admin.SettingsRequest;
import cn.shuxiang.room.security.Actor;

import java.util.*;

/** 系统管理业务接口。控制器依赖此接口，具体步骤和事务见 {@link cn.shuxiang.room.service.impl.AdminServiceImpl}。 */
public interface AdminService {
    /** 读取唯一的书屋设置。前端用它预览应还日，借出时后端会再读一次。 */
    Row settings();

    /** 按版本号更新借阅规则。规则只参与后续操作，已有借阅单的应还日期保留。 */
    Row updateSettings(Actor actor, SettingsRequest input);

    /** 返回角色、可分配权限及其依赖关系，供前端绘制角色编辑表单。 */
    Map<String, Object> roles();

    /** 校验权限代码和依赖项后新增自定义角色，同时记录操作者。 */
    void addRole(Actor actor, RoleRequest r);

    /** 校验保留角色、在用模板与未完成任务。任一检查失败都会回滚角色变更。 */
    void editRole(String code, Actor actor, RoleRequest r);

    /** 按登录名或显示名分页查询账号。结果只含管理所需字段，不返回密码摘要。 */
    PageResult users(String q, int page, int size);

    /** 规范化登录名后创建账号，仅保存经过 BCrypt 处理的密码，返回新账号编号。 */
    Map<String, Long> addUser(Actor actor, AccountRequest input);

    /** 修改账号或重置密码后递增凭据版本，旧会话在下次请求时失效。密码留空表示保留原密码。 */
    void editUser(long id, Actor actor, AccountRequest input);

    /** 按操作人、动作或对象检索审计日志，供管理员回溯关键操作。 */
    PageResult audit(String q, int page, int size);
}
