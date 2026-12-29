package cn.shuxiang.room.bootstrap;

import cn.shuxiang.room.mapper.table.AppRoleTableMapper;
import cn.shuxiang.room.mapper.table.AppUserTableMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.FlowEngineService;

import org.springframework.stereotype.Component;

import java.time.*;
import java.util.*;

/** 仅在首次创建演示库时生成虚构书目、读者、借阅与活动。日期以安装日为基准，之后不会每天重置。 */
@Component
class DemoData {
    /** 查询演示馆员的账号资料。 */
    private final AppUserTableMapper users;

    /** 查询演示馆员的角色名称和权限。 */
    private final AppRoleTableMapper roles;

    /** 写入用于演示的业务数据。 */
    private final SeedStore db;

    /** 为演示活动和表单创建审批申请。 */
    private final FlowEngineService engine;

    DemoData(
            AppUserTableMapper users,
            AppRoleTableMapper roles,
            SeedStore db,
            FlowEngineService engine) {
        this.users = users;
        this.roles = roles;

        this.db = db;
        this.engine = engine;
    }

    /** 演示书目清单，每行包含书名、作者和分类。 */
    private static final String CATALOG =
            """
            山茶文具店|小川糸|文学
            昆虫记|法布尔|自然科学
            城南旧事|林海音|儿童文学
            平凡的世界|路遥|文学
            小王子|圣埃克苏佩里|儿童文学
            乡土中国|费孝通|人文社科
            活着|余华|文学
            额尔古纳河右岸|迟子建|文学
            追风筝的人|卡勒德·胡赛尼|文学
            夏洛的网|E·B·怀特|儿童文学
            从一到无穷大|乔治·伽莫夫|自然科学
            中国历代政治得失|钱穆|人文社科
            诗经|佚名|古典文学
            森林报|维·比安基|自然科学
            苏东坡传|林语堂|历史传记
            了不起的狐狸爸爸|罗尔德·达尔|儿童文学
            时间简史|斯蒂芬·霍金|自然科学
            人间草木|汪曾祺|文学
            朝花夕拾|鲁迅|文学
            傅雷家书|傅雷|人文社科
            明朝那些事儿|当年明月|历史传记
            牧羊少年奇幻之旅|保罗·柯艾略|文学
            西游记|吴承恩|古典文学
            史记|司马迁|历史传记
            万物有灵且美|吉米·哈利|自然科学
            本草纲目|李时珍|农业科技
            唐诗三百首|蘅塘退士|古典文学
            齐民要术|贾思勰|农业科技
            天工开物|宋应星|农业科技
            瓦尔登湖|梭罗|文学
            小巴掌童话|张秋生|儿童文学
            鲁滨逊漂流记|丹尼尔·笛福|儿童文学
            青铜葵花|曹文轩|儿童文学
            飞鸟集|泰戈尔|文学
            大地上的事情|苇岸|文学
            给孩子的诗|北岛 编|儿童文学
            中国古代寓言故事|多位作者|古典文学
            一百条裙子|埃莉诺·埃斯特斯|儿童文学
            乡下人的一天|青禾村编写组|乡土文化
            山野四季观察手册|田野课堂编写组|自然科学
            稻田里的朋友|禾苗科普小组|农业科技
            会飞的种子|自然教育小组|儿童绘本
            一粒种子的旅行|安妮·默勒|儿童绘本
            窗边的小豆豆|黑柳彻子|儿童文学
            草房子|曹文轩|儿童文学
            边城|沈从文|文学
            """;

    /** 依次生成有关联的示例数据，返回示例读者的内部编号，供 Bootstrap 绑定 reader 账号。 */
    long populate(long admin, long librarian, long eventFlow, long formId) {
        LocalDate today = db.today();
        var copies = new ArrayList<Long>();
        int index = 0;
        for (String line : CATALOG.lines().toList()) {
            String[] parts = line.split("[|]");
            long book =
                    db.insert(
                            "insert into book(title,author,category,shelf,created_at)"
                                    + " values(?,?,?,?,?)",
                            parts[0],
                            parts[1],
                            parts[2],
                            String.format("%c 区 · %02d 架", 'A' + index % 5, 1 + index / 5),
                            today.minusDays(300).atTime(9, 0));
            for (int j = 1; j <= 10 + index % 9; j++) {
                copies.add(
                        db.insert(
                                "insert into copy(book_id,barcode,created_at) values(?,?,?)",
                                book,
                                String.format("TS%05d-%03d", book, j),
                                today.minusDays(300).atTime(9, 0)));
            }
            index++;
        }
        List<Long> members = new ArrayList<>();
        String surnames = "沈陆黄刘李周陈林杨许魏罗宋郑赵何";
        String[] names = {
            "小禾", "雨桐", "明远", "春晓", "书言", "文静", "志成", "南星", "一诺", "小满", "安然", "思齐", "云舟", "向阳",
            "海燕", "嘉木"
        };
        String[] villages = {"青禾村", "石桥村", "柳溪村", "向阳村", "长乐村"};
        for (int i = 0; i < 236; i++) {
            String name =
                    i == 0 ? "陈小禾" : "" + surnames.charAt(i % surnames.length()) + names[i / 16];
            LocalDate joined =
                    i < 218
                            ? today.minusDays(270 - i % 190)
                            : today.minusDays((i - 218) % today.getDayOfMonth());
            members.add(
                    db.insert(
                            "insert into member(card_no,name,village,joined_on) values(?,?,?,?)",
                            String.format("QH%04d", i + 1),
                            name,
                            villages[i % 5],
                            joined));
        }
        Collections.shuffle(copies, new Random(73));
        Deque<Long> stock = new ArrayDeque<>(copies);
        int copyIndex = 0;
        int[] recent = {16, 28, 21, 35, 25, 32, 23};
        for (int ago = 39; ago >= 0; ago--) {
            int count = ago < 7 ? recent[6 - ago] : (ago * 13 % 17) + 10;
            for (int j = 0; j < count; j++) {
                long copy = stock.removeFirst();
                int memberIndex = (copyIndex * 7 + 3) % 216;
                long member = members.get(memberIndex);
                LocalDateTime start = today.minusDays(ago).atTime(8 + j % 10, j * 7 % 60);
                if (ago == 0) start = earlierToday(j, count);
                int duration = 1 + (ago * 5 + j * 3) % 7;
                boolean open = (ago >= 27 && ago <= 34 && j == 1) || ago < duration;
                if (!open) stock.addLast(copy);
                if (ago == 0 && j == 0) member = members.get(0);
                if (open) {
                    db.change("update copy set state='ON_LOAN' where id=?", copy);
                }

                LocalDateTime finish =
                        ago > duration ? start.plusDays(duration) : earlierToday(j, count);
                db.insert(
                        """
insert into loan(copy_id,member_id,borrowed_at,due_date,returned_at,issued_by,received_by,open_copy_id)
values(?,?,?,?,?,?,?,?)
""",
                        copy,
                        member,
                        start,
                        start.toLocalDate().plusDays(30),
                        open ? null : finish,
                        librarian,
                        open ? null : librarian,
                        open ? copy : null);
                copyIndex++;
            }
        }

        var user = users.selectById(librarian);
        var staff = Actor.from(user, roles.selectById(user.getRoleCode()));
        for (int i = 3; i >= 1; i--) {
            event(
                    "乡村读书会 · 第 " + (8 - i) + " 期",
                    "读书会",
                    "书屋阅览室",
                    "沈老师",
                    today.minusDays(i * 5L).atTime(14, 0),
                    24,
                    "FINISHED",
                    "围坐在一起，聊聊最近读过的一本书。",
                    staff.id(),
                    members,
                    12 + i);
        }
        long draft =
                event(
                        "村史口述故事采集",
                        "乡土文化",
                        "村史馆",
                        "周晓棠",
                        today.plusDays(9).atTime(9, 0),
                        16,
                        "PENDING",
                        "采访村里的长者，收集整理青禾村的乡土故事。",
                        staff.id(),
                        members,
                        0);
        engine.start(
                staff,
                eventFlow,
                "EVENT",
                draft,
                "村史口述故事采集",
                db.one("select * from reading_event where id=?", draft));
        event(
                "田野里的自然笔记",
                "自然课堂",
                "村口稻田",
                "田老师",
                today.plusDays(6).atTime(9, 30),
                24,
                "PUBLISHED",
                "带上铅笔和本子，一起记录稻田的颜色与声音。",
                admin,
                members,
                13);
        event(
                "星空下的诗歌夜",
                "诗歌朗诵",
                "书屋前院",
                "周晓棠",
                today.plusDays(4).atTime(18, 30),
                40,
                "PUBLISHED",
                "将诗句读给夜空和邻居听，欢迎带一首你喜欢的诗。",
                admin,
                members,
                27);
        event(
                "乡土读书会 ·《边城》",
                "读书会",
                "二楼阅览室",
                "林馆长",
                today.plusDays(2).atTime(14, 30),
                20,
                "PUBLISHED",
                "共读沈从文笔下的茶峒，分享你记忆里的故乡。",
                admin,
                members,
                15);
        event(
                "亲子绘本共读时光",
                "亲子阅读",
                "儿童阅读区",
                "沈老师",
                db.now().minusMinutes(5),
                30,
                "PUBLISHED",
                "以种子和春天为主题的绘本共读，结束后一起制作种子书签。",
                librarian,
                members,
                18);
        var form = db.one("select * from form_def where id=?", formId);
        var answers =
                Map.of(
                        "donor",
                        "青禾村爱心小组",
                        "category",
                        "儿童读物",
                        "quantity",
                        "32",
                        "books",
                        "绘本与科学启蒙读物");
        long entry =
                db.insert(
                        """
insert into form_entry(form_id,form_name,form_rev,fields_json,answers_json,state,creator_id,created_at)
values(?,?,1,?,?,'PENDING',?,?)
""",
                        formId,
                        form.str("name"),
                        form.str("fieldsJson"),
                        db.encode(answers),
                        librarian,
                        db.now());
        engine.start(
                staff,
                form.num("flowId"),
                "FORM",
                entry,
                form.str("name") + " #" + entry,
                Map.of(
                        "fields",
                        db.decode(form.str("fieldsJson")),
                        "answers",
                        answers,
                        "version",
                        1));
        db.audit(staff, "初始化示例", "演示数据与业务模板");
        return members.get(0);
    }

    /** 在当天已过去的时段分配操作时间，避免工作台出现未来的借还记录。 */
    private LocalDateTime earlierToday(int i, int n) {
        int now = db.now().toLocalTime().toSecondOfDay();
        int start = Math.min(now, 8 * 3600);
        return db.today()
                .atStartOfDay()
                .plusSeconds(start + (long) (now - start) * (i + 1) / (n + 1));
    }

    /** 写入活动和示例名单，使用同一个活动编号关联每条报名记录。 */
    private long event(
            String title,
            String kind,
            String location,
            String host,
            LocalDateTime start,
            int capacity,
            String state,
            String description,
            long creator,
            List<Long> members,
            int registrations) {
        long id =
                db.insert(
                        """
insert into reading_event(title,kind,location,host,starts_at,ends_at,capacity,description,state,creator_id)
values(?,?,?,?,?,?,?,?,?,?)
""",
                        title,
                        kind,
                        location,
                        host,
                        start,
                        start.plusMinutes(105),
                        capacity,
                        description,
                        state,
                        creator);
        LocalDateTime deadline = start.isBefore(db.now()) ? start : db.now();
        for (int i = 0; i < registrations; i++)
            db.insert(
                    "insert into signup(event_id,member_id,registered_at,checked_at)"
                            + " values(?,?,?,?)",
                    id,
                    members.get(i + 1),
                    deadline.minusHours(i + 3),
                    ("FINISHED".equals(state) || start.isBefore(db.now()) && i < 6)
                            ? start.minusMinutes(10L - i % 10)
                            : null);
        return id;
    }
}
