package cn.shuxiang.room.controller;

import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.DashboardService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 工作台与通知角标。区分书目种数、实物册数和未归还借阅笔数，统一使用书屋本地日期。 */
@RestController
@RequestMapping("/api")
public class DashboardController {
    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    /** 统计当前用户可办理的待审批事项和可见的逾期记录。读者只看到本人的逾期数。 */
    @GetMapping("/inbox")
    public Map<String, Long> inbox(@AuthenticationPrincipal Actor actor) {
        return service.inbox(actor);
    }

    /** 汇总馆藏、借阅、读者、活动与热门书目。days 只接受 7、14、30，借阅提醒另行检查权限。 */
    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('board')")
    public Map<String, Object> dashboard(
            @AuthenticationPrincipal Actor actor, @RequestParam(defaultValue = "7") int days) {
        return service.dashboard(actor, days);
    }
}
