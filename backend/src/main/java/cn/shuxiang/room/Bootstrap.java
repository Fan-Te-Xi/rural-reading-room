package cn.shuxiang.room;

import cn.shuxiang.room.FlowEngine.Node;
import cn.shuxiang.room.FormSchema.Field;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class Bootstrap implements ApplicationRunner {
    private final Store db;
    private final PasswordEncoder encoder;
    private final DemoData demoData;
    private final boolean demo;
    private final String initialPassword;
    private final String bind;

    Bootstrap(Store db, PasswordEncoder encoder, DemoData demoData,
            @Value("${room.demo}") boolean demo,@Value("${room.initial-password}") String initialPassword,
            @Value("${server.address}") String bind) {
        this.db=db;
        this.encoder=encoder;
        this.demoData=demoData;
        this.demo=demo;
        this.initialPassword=initialPassword;
        this.bind=bind;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (demo && !Set.of("127.0.0.1","::1","localhost").contains(bind))
            throw new IllegalStateException("演示账号只能在本机开启。正式部署请关闭 ROOM_DEMO 并使用全新数据库。");
        db.one("select id from room_settings where id=1 for update");
        Row installed = db.find("select demo from install_info where id=1");
        if (installed!=null) {
            if (installed.flag("demo")!=demo) throw new IllegalStateException("演示与正式环境必须使用不同数据库，请调整 DB_URL。");
            return;
        }
        String password = demo ? "Read@2026!" : initialPassword;
        if (password.isBlank()) throw new IllegalStateException(
            "首次运行请设置 ROOM_ADMIN_PASSWORD（至少 10 个字符），或设置 ROOM_DEMO=true 在本机试用。");
        AuthController.passwordPolicy(password);
        db.update("insert into install_info(id,demo,installed_at) values(1,?,?)",demo,db.now());
        role("ADMIN","系统管理员",String.join(",",Permissions.ALL.keySet()));
        role("LIBRARIAN","书屋馆员","board,book.read,book.edit,member.read,member.edit,loan.read,loan.edit,"+
            "event.read,event.edit,event.attend,form.read,form.edit,flow.review,report.export");
        role("VOLUNTEER","志愿者","board,book.read,event.read,event.attend,member.read,form.read");
        role("READER","读者","self,book.read,event.read,form.read");
        long admin = user("admin",demo?"林馆长":"管理员",password,"ADMIN",null);
        long eventFlow = template("阅读活动发布审批","EVENT",List.of(new Node("馆长审核","ADMIN",true)));
        long formFlow = template("书屋事务审批","FORM",List.of(new Node("馆长审核","ADMIN",true)));
        if (demo) {
            template("阅读活动两级审批","EVENT",List.of(new Node("馆员初审","LIBRARIAN",false),new Node("馆长复核","ADMIN",true)));
            template("物资申领审批","FORM",List.of(new Node("库存核对","LIBRARIAN",false),new Node("馆长确认","ADMIN",true)));
        }
        long form = form("图书捐赠登记","登记捐赠图书的来源、数量与书目，审核通过后由馆员办理入库。",formFlow,
            new Field("donor","捐赠人或单位","text",true,List.of()),
            new Field("category","图书类别","select",true,List.of("儿童读物","文学","科普","农业技术","其他")),
            new Field("quantity","捐赠册数","integer",true,List.of()),
            new Field("books","书目与备注","textarea",false,List.of()));
        form("读者荐购单","告诉我们你想在书屋读到的下一本书。",null,
            new Field("bookTitle","书名","text",true,List.of()),new Field("author","作者","text",false,List.of()),
            new Field("reason","推荐理由","textarea",true,List.of()));
        form("志愿服务报名","选择方便的日期和服务内容，提交值班申请。",formFlow,
            new Field("person","姓名","text",true,List.of()),new Field("serviceDate","服务日期","date",true,List.of()),
            new Field("job","服务内容","select",true,List.of("整理书架","借还协助","活动协助","绘本领读")),
            new Field("commitment","我会按约定时间到场","checkbox",true,List.of()));
        if (demo) {
            long librarian=user("librarian","沈老师",password,"LIBRARIAN",null);
            user("volunteer","周晓棠",password,"VOLUNTEER",null);
            long member=demoData.populate(admin,librarian,eventFlow,form);
            user("reader","陈小禾",password,"READER",member);
        }
    }

    private void role(String code,String label,String permissions) {
        db.update("insert into app_role(code,label,permissions,built_in) values(?,?,?,true)",code,label,permissions);
    }

    private long user(String name,String display,String password,String role,Long member) {
        return db.insert("""
            insert into app_user(username,display_name,password_hash,role_code,member_id,created_at)
            values(?,?,?,?,?,?)
            """,name,display,encoder.encode(password),role,member,db.now());
    }

    private long template(String name,String purpose,List<Node> nodes) {
        return db.insert("insert into flow_template(name,purpose,nodes) values(?,?,?)",name,purpose,db.encode(nodes));
    }

    private long form(String name,String description,Long flow,Field... fields) {
        return db.insert("""
            insert into form_def(name,description,fields_json,flow_id,published,updated_at) values(?,?,?,?,true,?)
            """,name,description,db.encode(FormSchema.validate(List.of(fields))),flow,db.now());
    }
}
