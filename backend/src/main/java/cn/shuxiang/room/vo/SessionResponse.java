package cn.shuxiang.room.vo;

import cn.shuxiang.room.security.Actor;

/**
 * 登录前 user 可以为空。token 是写请求使用的 CSRF 令牌，today 和 now 采用书屋时区。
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
