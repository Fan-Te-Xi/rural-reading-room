package cn.shuxiang.room.generated;

import cn.shuxiang.room.*;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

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

    public record Input(Integer rev, Map<String,String> answers) {}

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

    @PutMapping("/{id}")
    @Transactional
    public void update(@PathVariable long id, @RequestBody Input input, @AuthenticationPrincipal Actor actor) {
        var values = GeneratedValues.bind(fields, input.answers());
        values.add(id);
        values.add(input.rev());
        db.change("update @@table@@ set @@update@@,rev=rev+1 where id=? and rev=?", values.toArray());
        db.audit(actor, "修改记录", TITLE + " #" + id);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public void delete(@PathVariable long id, @RequestParam int rev, @AuthenticationPrincipal Actor actor) {
        db.change("delete from @@table@@ where id=? and rev=?", id, rev);
        db.audit(actor, "删除记录", TITLE + " #" + id);
    }
}
