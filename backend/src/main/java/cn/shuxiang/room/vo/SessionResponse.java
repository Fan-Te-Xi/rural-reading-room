package cn.shuxiang.room.vo;

import cn.shuxiang.room.security.Actor;

import java.util.*;

/** 登录前 user 可以为空。token 是写请求使用的 CSRF 令牌，today 和 now 采用书屋时区。 */
public record SessionResponse(
        Actor user, String token, String roomName, boolean demo, String today, String now) {}
