package cn.shuxiang.room.entity;


/**
 * 角色与权限。对应 qinghe_library.app_role 表的一行。
 *
 * @param code 角色代码，主键
 * @param label 角色名称
 * @param permissions 权限代码列表，逗号分隔
 * @param builtIn 是否为内置角色
 * @param rev 并发修改版本号
 */
public record AppRole(
        String code, String label, String permissions, Boolean builtIn, Integer rev) {}
