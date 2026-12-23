package cn.shuxiang.room;

import cn.shuxiang.room.FormSchema.Field;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class FormController {
    private static final String EDIT = "hasAuthority('form.edit')";
    private static final String READ = "hasAuthority('form.read')";
    private final Store db;
    private final FlowEngine engine;
    public FormController(Store db,FlowEngine engine) {this.db=db;this.engine=engine;}

    @GetMapping("/forms")
    @PreAuthorize(READ)
    public List<Row> list(@AuthenticationPrincipal Actor actor) {
        boolean editor = actor.can("form.edit");
        var rows = db.rows("""
            select f.*,t.name as flow_name,
              (select count(*) from form_entry x where x.form_id=f.id and (?=true or x.creator_id=?)) as entries
            from form_def f left join flow_template t on t.id=f.flow_id
            where (?=true or f.published=true) order by f.updated_at desc,f.id desc
            """,editor,actor.id(),editor);
        rows.forEach(this::fields);
        return rows;
    }

    private void fields(Row r) { r.put("fields",db.decode((String) r.remove("fieldsJson"))); }

    public record Definition(@NotBlank @Size(max=60) String name,@Size(max=400) String description,
        List<Field> fields, Long flowId,boolean published,Integer rev) {}

    private String validate(Definition d) {
        if (d.flowId!=null) {
            Row flow = db.one("select purpose,enabled from flow_template where id=? for update",d.flowId);
            Problem.check(flow.str("purpose").equals("FORM") && (flow.flag("enabled") || !d.published),
                "请关联已启用的表单审批流程");
        }
        return db.encode(FormSchema.validate(d.fields));
    }

    @PostMapping("/forms")
    @PreAuthorize(EDIT)
    @Transactional
    public Map<String,Long> create(@AuthenticationPrincipal Actor actor,@RequestBody @Valid Definition d) {
        long id = db.insert("""
            insert into form_def(name,description,fields_json,flow_id,published,updated_at) values(?,?,?,?,?,?)
            """,d.name.strip(),CatalogController.clean(d.description),validate(d),d.flowId,d.published,db.now());
        db.audit(actor,"创建表单",d.name);
        return Map.of("id",id);
    }

    @PutMapping("/forms/{id}")
    @PreAuthorize(EDIT)
    @Transactional
    public void update(@PathVariable long id,@AuthenticationPrincipal Actor actor,@Valid @RequestBody Definition d) {
        db.change("""
            update form_def set name=?,description=?,fields_json=?,flow_id=?,published=?,updated_at=?,rev=rev+1
            where id=? and rev=?
            """,d.name.strip(),CatalogController.clean(d.description),validate(d),d.flowId,d.published,db.now(),id,d.rev);
        db.audit(actor,d.published?"发布表单":"保存表单草稿",d.name);
    }

    public record Fill(@Positive int rev,@NotNull Map<String,String> answers) {}

    @PostMapping("/forms/{id}/entries")
    @PreAuthorize(READ)
    @Transactional
    public Map<String,Object> fill(@PathVariable long id,@AuthenticationPrincipal Actor actor,@Valid @RequestBody Fill input) {
        Row form=db.one("select * from form_def where id=? for update",id);
        if (!form.flag("published") || input.rev!=form.num("rev")) throw Problem.conflict("该表单已更新或下线，请重新打开表单");
        var fields=db.decodeList(form.str("fieldsJson"),Field.class);
        var answers=FormSchema.answers(fields,input.answers);
        Long flowId = form.optionalId("flowId");
        String state = flowId==null?"SUBMITTED":"PENDING";
        long entry=db.insert("""
            insert into form_entry(form_id,form_name,form_rev,fields_json,answers_json,state,creator_id,created_at)
            values(?,?,?,?,?,?,?,?)
            """,id,form.str("name"),input.rev,form.str("fieldsJson"),db.encode(answers),state,actor.id(),db.now());
        var result=new LinkedHashMap<String,Object>();
        result.put("id",entry);
        result.put("state",state);
        if (flowId!=null) {
            long instance = engine.start(actor,flowId,"FORM",entry,form.str("name")+" #"+entry,
                Map.of("fields",fields,"answers",answers,"version",input.rev));
            result.put("flowId",instance);
        }
        db.audit(actor,"提交表单",form.str("name")+" #"+entry);
        return result;
    }

    @GetMapping("/entries")
    @PreAuthorize(READ)
    public Store.Page entries(@AuthenticationPrincipal Actor actor,@RequestParam(required=false) Long formId,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size) {
        String sql = """
            select e.*,u.display_name as creator from form_entry e join app_user u on u.id=e.creator_id
            where (?=true or e.creator_id=?)
            """;
        var args = new ArrayList<Object>(List.of(actor.can("form.edit"),actor.id()));
        if (formId!=null) { sql+=" and e.form_id=?";args.add(formId); }
        Store.Page data = db.page(sql,"e.id desc",page,size,args.toArray());
        data.items().forEach(r->{
            fields(r);
            r.put("answers",db.decode((String) r.remove("answersJson")));
        });
        return data;
    }
}
