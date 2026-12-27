package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 数据库安装信息。对应 qinghe_library.install_info 表的一行。
 *
 * @param id 单例编号，固定为 1，主键
 * @param demo 是否使用演示模式，防止混用环境
 * @param installedAt 首次初始化时间
 */
public record InstallInfo(Integer id, Boolean demo, LocalDateTime installedAt) {}
