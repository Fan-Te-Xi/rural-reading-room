package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.GeneratedId;
import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.flow.DecisionRequest;
import cn.shuxiang.room.dto.flow.FlowNodeDTO;
import cn.shuxiang.room.dto.flow.FlowTemplateRequest;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.FlowMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.FlowEngineService;
import cn.shuxiang.room.service.FlowService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 审批模板、流程实例和待办处理。由 FlowController 传入已校验的参数。 */
@Service
public class FlowServiceImpl implements FlowService {
    private final RoomSupport db;
    private final FlowMapper mapper;
    private final FlowEngineService engine;

    public FlowServiceImpl(FlowMapper mapper, RoomSupport db, FlowEngineService engine) {
        this.mapper = mapper;
        this.db = db;
        this.engine = engine;
    }

    /** 按使用者权限筛出可用于活动、表单或流程管理的模板。 */
    @Override
    public List<Row> templates(Actor actor) {
        boolean all = actor.can("flow.edit");
        var result = mapper.templates(all);
        result.removeIf(
                r ->
                        !all
                                && !actor.can(
                                        r.str("purpose").equals("EVENT")
                                                ? "event.edit"
                                                : "form.edit"));
        result.forEach(r -> r.put("nodes", db.decode(r.str("nodes"))));
        return result;
    }

    /** 列出可承担审核任务的角色，供流程设计器的角色下拉框使用。 */
    @Override
    public List<Row> roles() {
        var roles = mapper.reviewRoles();
        roles.removeIf(
                r -> !Arrays.asList(r.str("permissions").split(",")).contains("flow.review"));
        roles.forEach(r -> r.remove("permissions"));
        return roles;
    }

    /** 校验节点和审核角色后保存模板，返回供活动或表单关联的编号。 */
    @Transactional
    @Override
    public Map<String, Long> create(Actor actor, FlowTemplateRequest t) {
        GeneratedId key = new GeneratedId();
        Problem.changed(
                mapper.addTemplate(
                        key,
                        t.name().strip(),
                        t.purpose(),
                        db.encode(engine.validate(t.nodes())),
                        t.enabled()));
        long id = key.getId();
        db.audit(actor, "新建流程模板", t.name());
        return Map.of("id", id);
    }

    /** 更新模板版本，保留原业务用途。停用前检查是否仍有已发布表单依赖它。 */
    @Transactional
    @Override
    public void edit(long id, Actor actor, FlowTemplateRequest t) {
        Problem.require(mapper.lockTemplate(id));
        if (!t.enabled()) Problem.check(mapper.publishedForms(id) == 0, "有已发布表单正使用该流程，请先停用表单或调整关联");
        Problem.changed(
                mapper.editTemplate(
                        t.name().strip(),
                        db.encode(engine.validate(t.nodes())),
                        t.enabled(),
                        id,
                        t.rev(),
                        t.purpose()));
        db.audit(actor, "修改流程模板", t.name());
    }

    /** 按待办、已办、本人发起或全部可见记录分页。查询条件由后端根据账号和角色决定。 */
    @Override
    public PageResult flows(Actor actor, String tab, int page, int size) {
        Problem.check(Set.of("mine", "done", "todo", "all").contains(tab), "未知审批视图");
        if ("todo".equals(tab) && !actor.can("flow.review"))
            return new PageResult(List.of(), 0, page, size);
        PageResult result =
                PageResult.from(
                        mapper.flows(
                                PageResult.request(page, size),
                                tab,
                                actor.id(),
                                actor.can("flow.review") ? actor.roleCode() : "",
                                actor.can("flow.edit")));
        result.items().forEach(row -> describe(actor, row));
        return result;
    }

    /** 解码节点快照，并计算当前用户可执行的动作，供页面显示审核和撤回按钮。 */
    private void describe(Actor actor, Row row) {
        var nodes = db.decodeList(row.str("nodes"), FlowNodeDTO.class);
        FlowNodeDTO node = nodes.get((int) row.num("stepNo") - 1);
        row.put("canReview", engine.canReview(actor, row, node));
        row.put(
                "canWithdraw",
                "PENDING".equals(row.str("state")) && row.num("initiatorId") == actor.id());
        row.put("nodes", nodes);
    }

    /** 先核验访问范围，再返回申请快照及逐步处理记录，防止通过猜测编号读取他人材料。 */
    @Override
    public Row detail(long id, Actor actor) {
        Row flow = Problem.require(mapper.summary(id));
        describe(actor, flow);
        Problem.allow(
                actor.can("flow.edit")
                        || flow.num("initiatorId") == actor.id()
                        || flow.flag("canReview")
                        || mapper.participated(id, actor.id()) > 0);
        flow.put("payload", db.decode(Problem.require(mapper.payload(id)).str("payload")));
        flow.put("history", mapper.history(id));
        return flow;
    }

    /** 接收审批动作，将当前账号、实例编号和预期节点交给引擎统一校验与提交。 */
    @Override
    public void decide(long id, Actor actor, DecisionRequest d) {
        engine.decide(actor, id, d.stepNo(), d.action(), Text.clean(d.comment()));
    }
}
