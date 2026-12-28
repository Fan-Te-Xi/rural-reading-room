package cn.shuxiang.room.generated;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.*;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.generated.@@class@@Mapper;
import cn.shuxiang.room.generated.@@class@@Controller.Input;
import org.springframework.stereotype.Service;
import cn.shuxiang.room.service.FormSchema;
import cn.shuxiang.room.service.GeneratedValues;


import java.util.*;
import org.springframework.transaction.annotation.Transactional;

/** 服务层负责校验字段和记录日志，数据库改动与日志共用事务。 */
@Service
public class @@class@@Service {
    private final @@class@@Mapper mapper;
    private final RoomSupport db;
    private final List<FormSchema.Field> fields;
    private static final String TITLE = @@title@@;
    private static final String SCHEMA = @@fields@@;

    public @@class@@Service(RoomSupport db,@@class@@Mapper mapper) {
        this.mapper=mapper;
        this.db=db;
        this.fields=FormSchema.validate(db.decodeList(SCHEMA,FormSchema.Field.class));
    }

    public PageResult list(int page,int size) {
        var result=PageResult.from(mapper.list(PageResult.request(page,size)));
        for (Row row: result.items()) {
            var answers = new LinkedHashMap<String,String>();
@@read@@
            row.put("answers", answers);
        }
        return result;
    }


    @Transactional
    public Map<String,Long> add(Input input,Actor actor) {
        var key=new GeneratedId();
        Problem.changed(mapper.add(key,GeneratedValues.bind(fields,input.answers()),actor.id(),db.now()));
        db.audit(actor,"新增记录",TITLE + " #" + key.getId());
        return Map.of("id",key.getId());
    }

    @Transactional
    public void update(long id,Input input,Actor actor) {
        Problem.changed(mapper.edit(GeneratedValues.bind(fields,input.answers()),id,input.rev()));
        db.audit(actor,"修改记录",TITLE + " #" + id);
    }

    @Transactional
    public void delete(long id,int rev,Actor actor) {
        Problem.changed(mapper.remove(id,rev));
        db.audit(actor,"删除记录",TITLE + " #" + id);
    }
}
