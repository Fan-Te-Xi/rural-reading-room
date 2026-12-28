package cn.shuxiang.room.service;

import cn.shuxiang.room.security.Actor;

import java.util.*;

/** 工作台统计业务接口。控制器依赖此接口，具体步骤和事务见 {@link cn.shuxiang.room.service.impl.DashboardServiceImpl}。 */
public interface DashboardService {
    /** 统计当前用户可办理的待审批事项和可见的逾期记录。读者只看到本人的逾期数。 */
    Map<String, Long> inbox(Actor actor);

    /** 汇总馆藏、借阅、读者、活动与热门书目。days 只接受 7、14、30，借阅提醒另行检查权限。 */
    Map<String, Object> dashboard(Actor actor, int days);
}
