package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.flow.DecisionRequest;
import cn.shuxiang.room.dto.flow.FlowNodeDTO;
import cn.shuxiang.room.dto.flow.FlowTemplateRequest;
import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.FlowHistory;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.FlowTemplate;
import cn.shuxiang.room.entity.FormDef;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.AppRoleMapper;
import cn.shuxiang.room.mapper.FlowEngineMapper;
import cn.shuxiang.room.mapper.FlowHistoryMapper;
import cn.shuxiang.room.mapper.FlowMapper;
import cn.shuxiang.room.mapper.FormMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.FlowEngineService;
import cn.shuxiang.room.service.FlowService;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 审批模板、流程实例和待办处理。由 FlowController 传入已校验的参数。 */
@Service
public class FlowServiceImpl implements FlowService {
    /** 查询拥有审批权限的角色。 */
    private final AppRoleMapper roleMapper;

    /** 检查已发布的表单是否正在使用待停用的审批模板。 */
    private final FormMapper forms;

    /** 读取提交审批时保存的业务内容。 */
    private final FlowEngineMapper instances;

    /** 检查当前用户是否办理过这份申请。 */
    private final FlowHistoryMapper history;

    /** 转换审批步骤和业务内容并记录操作日志。 */
    private final RoomSupport db;

    /** 管理审批模板并查询申请列表、详情和办理记录。 */
    private final FlowMapper mapper;

    /** 检查审批规则并执行同意、驳回或撤回操作。 */
    private final FlowEngineService engine;

    public FlowServiceImpl(
            AppRoleMapper roleMapper,
            FormMapper forms,
            FlowEngineMapper instances,
            FlowHistoryMapper history,
            FlowMapper mapper,
            RoomSupport db,
            FlowEngineService engine) {
        this.roleMapper = roleMapper;

        this.forms = forms;
        this.instances = instances;
        this.history = history;

        this.mapper = mapper;
        this.db = db;
        this.engine = engine;
    }

    /** 按使用者权限筛出可用于活动、表单或流程管理的模板。 */
    @Override
    public List<Row> templates(Actor actor) {
        boolean all = actor.can("flow.edit");
        var result = new ArrayList<Row>();
        for (var template :
                mapper.selectList(
                        Wrappers.<FlowTemplate>lambdaQuery()
                                .eq(!all, FlowTemplate::getEnabled, true)
                                .orderByAsc(FlowTemplate::getId))) {
            String permission = "EVENT".equals(template.getPurpose()) ? "event.edit" : "form.edit";
            if (!all && !actor.can(permission)) continue;
            Row row = new Row();
            row.put("id", template.getId());
            row.put("name", template.getName());
            row.put("purpose", template.getPurpose());
            row.put("nodes", db.decode(template.getNodes()));
            row.put("rev", template.getRev());
            row.put("enabled", template.getEnabled());
            result.add(row);
        }
        return result;
    }

    /** 列出可承担审核任务的角色，供流程设计器的角色下拉框使用。 */
    @Override
    public List<Row> roles() {
        var roles = new ArrayList<Row>();
        for (var role :
                roleMapper.selectList(
                        Wrappers.<AppRole>lambdaQuery().orderByAsc(AppRole::getCode))) {
            if (!Arrays.asList(role.getPermissions().split(",")).contains("flow.review")) continue;
            Row row = new Row();
            row.put("code", role.getCode());
            row.put("label", role.getLabel());
            roles.add(row);
        }
        return roles;
    }

    /** 校验节点和审核角色后保存模板，返回供活动或表单关联的编号。 */
    @Transactional
    @Override
    public Map<String, Long> create(Actor actor, FlowTemplateRequest t) {
        FlowTemplate template = new FlowTemplate();
        template.setName(t.name().strip());
        template.setPurpose(t.purpose());
        template.setNodes(db.encode(engine.validate(t.nodes())));
        template.setEnabled(t.enabled());
        Problem.changed(mapper.insert(template));
        long id = template.getId();
        db.audit(actor, "新建流程模板", t.name());
        return Map.of("id", id);
    }

    /** 更新模板版本，保留原业务用途。停用前检查是否仍有已发布表单依赖它。 */
    @Transactional
    @Override
    public void edit(long id, Actor actor, FlowTemplateRequest t) {
        Problem.require(mapper.lockTemplate(id));
        if (!t.enabled())
            Problem.check(
                    !forms.exists(
                            Wrappers.<FormDef>lambdaQuery()
                                    .eq(FormDef::getFlowId, id)
                                    .eq(FormDef::getPublished, true)),
                    "有已发布表单正使用该流程，请先停用表单或调整关联");
        Problem.changed(
                mapper.update(
                        Wrappers.<FlowTemplate>lambdaUpdate()
                                .set(FlowTemplate::getName, t.name().strip())
                                .set(FlowTemplate::getNodes, db.encode(engine.validate(t.nodes())))
                                .set(FlowTemplate::getEnabled, t.enabled())
                                .setIncrBy(FlowTemplate::getRev, 1)
                                .eq(FlowTemplate::getId, id)
                                .eq(FlowTemplate::getRev, t.rev())
                                .eq(FlowTemplate::getPurpose, t.purpose())));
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
        row.put(
                "canReview",
                engine.canReview(
                        actor,
                        row.str("assignedRole"),
                        row.num("initiatorId"),
                        row.str("state"),
                        node));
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
                        || history.exists(
                                Wrappers.<FlowHistory>lambdaQuery()
                                        .eq(FlowHistory::getInstanceId, id)
                                        .eq(FlowHistory::getActorId, actor.id())));
        flow.put(
                "payload",
                db.decode(
                        Problem.require(
                                        instances.selectOne(
                                                Wrappers.<FlowInstance>lambdaQuery()
                                                        .select(FlowInstance::getPayload)
                                                        .eq(FlowInstance::getId, id)))
                                .getPayload()));
        flow.put("history", mapper.history(id));
        return flow;
    }

    /** 接收审批动作，将当前账号、实例编号和预期节点交给引擎统一校验与提交。 */
    @Override
    public void decide(long id, Actor actor, DecisionRequest d) {
        engine.decide(actor, id, d.stepNo(), d.action(), Text.clean(d.comment()));
    }
}
