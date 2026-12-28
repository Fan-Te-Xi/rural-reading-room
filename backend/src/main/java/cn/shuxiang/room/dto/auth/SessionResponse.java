package cn.shuxiang.room.dto.auth;

import cn.shuxiang.room.security.Actor;

/**
 * 向前端返回当前登录状态、书屋设置和按书屋时区计算的时间。
 *
 * @param user 当前账号及权限，尚未登录时为空
 * @param token 写请求要带回的 CSRF 令牌
 * @param roomName 系统当前使用的书屋名称
 * @param demo 是否显示本地演示入口
 * @param today 书屋今天的日期，用于计算剩余天数
 * @param now 书屋当前时间，用于判断活动能否签到
 */
public record SessionResponse(
        Actor user, String token, String roomName, boolean demo, String today, String now) {}
