package cn.shuxiang.room.generated;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.service.FormSchema;
import cn.shuxiang.room.service.GeneratedValues;


import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** 生成模块 @@module@@，读写 @@table@@。接入项目时请为目标角色分配相应的业务权限。 */
@RestController
@RequestMapping("/api/generated/@@module@@")
@PreAuthorize("hasAuthority('code.generate')")
public class @@class@@Controller {
    private final Store db;
    private final List<FormSchema.Field> fields;
    private static final String TITLE = @@title@@;
    private static final String SCHEMA = @@fields@@;

    public @@class@@Controller(Store db) {
        this.db = db;
        this.fields = FormSchema.validate(db.decodeList(SCHEMA, FormSchema.Field.class));
    }

    /** answers 按字段代码存放输入值，rev 在修改或删除时用于检查是否有其他人先更新。 */
    public record Input(Integer rev, Map<String,String> answers) {}

    /** 将各个数据库列还原成动态表单使用的答案对象，供列表与编辑弹窗共用。 */
    @GetMapping
    public Store.Page list(@RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="10") int size) {
        var result = db.page("select * from @@table@@", "id desc", page, size);
        for (Row row: result.items()) {
            var answers = new LinkedHashMap<String,String>();
@@read@@
            row.put("answers", answers);
        }
        return result;
    }

    /** 先按字段顺序校验并转换输入，再从当前会话取得操作者。写入与审计共用事务。 */
    @PostMapping
    @Transactional
    public Map<String,Long> add(@RequestBody Input input, @AuthenticationPrincipal Actor actor) {
        var values = GeneratedValues.bind(fields, input.answers());
        values.add(actor.id());
        values.add(db.now());
        long id = db.insert("insert into @@table@@(@@columns@@,creator_id,created_at) values(@@placeholders@@,?,?)",
            values.toArray());
        db.audit(actor, "新增记录", TITLE + " #" + id);
        return Map.of("id", id);
    }

    /** 主键和版本必须同时匹配，更新成功后版本加一。 */
    @PutMapping("/{id}")
    @Transactional
    public void update(@PathVariable long id, @RequestBody Input input, @AuthenticationPrincipal Actor actor) {
        var values = GeneratedValues.bind(fields, input.answers());
        values.add(id);
        values.add(input.rev());
        db.change("update @@table@@ set @@update@@,rev=rev+1 where id=? and rev=?", values.toArray());
        db.audit(actor, "修改记录", TITLE + " #" + id);
    }

    /** 删除前再次核验版本，避免误删其他人刚刚修订的记录。 */
    @DeleteMapping("/{id}")
    @Transactional
    public void delete(@PathVariable long id, @RequestParam int rev, @AuthenticationPrincipal Actor actor) {
        db.change("delete from @@table@@ where id=? and rev=?", id, rev);
        db.audit(actor, "删除记录", TITLE + " #" + id);
    }
}
