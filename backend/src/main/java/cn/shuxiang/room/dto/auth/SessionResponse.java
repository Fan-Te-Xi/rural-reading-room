package cn.shuxiang.room.dto.auth;

import cn.shuxiang.room.security.Actor;

/**
 * 返回当前登录身份、书屋信息和当地时间。
 *
 * @param user 当前账号及权限，尚未登录时为空
 * @param token 写请求要带回的 CSRF 令牌
 * @param roomName 系统当前使用的书屋名称
 * @param demo 是否显示本地演示入口
 * @param today 书屋今天的日期，用于计算剩余天数
 * @param now 书屋当前时间，用于判断活动能否签到
 */
public record SessionResponse(
        // 当前登录的用户及权限，未登录时为空。
        Actor user,

        // 提交写入请求时需要携带的 CSRF 令牌。
        String token,

        // 书屋名称。
        String roomName,

        // 是否启用演示模式。
        boolean demo,

        // 书屋所在地的当前日期。
        String today,

        // 书屋所在地的当前时间。
        String now) {}
