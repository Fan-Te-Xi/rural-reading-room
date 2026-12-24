-- 仅查询。若有新增扩展模块，实际表数会增加。
-- 1. 同一架构内 16 张应用表，另有 Flyway 独立维护的迁移历史表。
SELECT table_schema, COUNT(*) AS application_tables
FROM information_schema.tables
WHERE table_schema = 'qinghe_library' AND table_type = 'BASE TABLE'
  AND table_name <> 'flyway_schema_history'
GROUP BY table_schema;

-- 2. 表名和字段数。
SELECT table_name, COUNT(*) AS columns_count
FROM information_schema.columns
WHERE table_schema = 'qinghe_library' AND table_name <> 'flyway_schema_history'
GROUP BY table_name ORDER BY table_name;

-- 3. 表之间的引用约束。
SELECT table_name, constraint_name
FROM information_schema.table_constraints
WHERE table_schema = 'qinghe_library' AND constraint_type = 'FOREIGN KEY'
ORDER BY table_name, constraint_name;

-- 4. 读者、借阅、复本及书目的联查。
SELECT l.id, m.card_no, b.title, c.barcode, l.borrowed_at, l.due_date, l.returned_at
FROM qinghe_library.loan l
JOIN qinghe_library.member m ON m.id = l.member_id
JOIN qinghe_library.copy c ON c.id = l.copy_id
JOIN qinghe_library.book b ON b.id = c.book_id
ORDER BY l.borrowed_at DESC, l.id DESC LIMIT 10;

-- 5. 每场活动的报名和签到人数，包括未报名的场次。
SELECT e.id, e.title, e.capacity, COUNT(s.id) AS registered, COUNT(s.checked_at) AS checked_in
FROM qinghe_library.reading_event e
LEFT JOIN qinghe_library.signup s ON s.event_id = e.id
GROUP BY e.id, e.title, e.capacity ORDER BY e.id;
