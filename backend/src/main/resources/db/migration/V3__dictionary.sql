-- 中英文表结构说明，H2 和 PostgreSQL 均可在数据库工具中直接查看。

COMMENT ON TABLE room_settings IS '书屋设置与借阅规则';
COMMENT ON COLUMN room_settings.id IS '单例编号，固定为 1';
COMMENT ON COLUMN room_settings.room_name IS '书屋名称';
COMMENT ON COLUMN room_settings.loan_days IS '每次借阅天数';
COMMENT ON COLUMN room_settings.loan_limit IS '每人同时在借册数上限';
COMMENT ON COLUMN room_settings.renew_limit IS '每笔借阅可续借次数';
COMMENT ON COLUMN room_settings.block_overdue IS '存在逾期时是否禁止新借';
COMMENT ON COLUMN room_settings.rev IS '并发修改版本号';

COMMENT ON TABLE app_role IS '角色与权限';
COMMENT ON COLUMN app_role.code IS '角色代码';
COMMENT ON COLUMN app_role.label IS '角色名称';
COMMENT ON COLUMN app_role.permissions IS '权限代码列表，逗号分隔';
COMMENT ON COLUMN app_role.built_in IS '是否为内置角色';
COMMENT ON COLUMN app_role.rev IS '并发修改版本号';

COMMENT ON TABLE member IS '读者与借阅证';
COMMENT ON COLUMN member.id IS '读者编号';
COMMENT ON COLUMN member.card_no IS '借阅证号，唯一';
COMMENT ON COLUMN member.name IS '读者姓名';
COMMENT ON COLUMN member.phone IS '联系电话';
COMMENT ON COLUMN member.village IS '村组或住址';
COMMENT ON COLUMN member.active IS '借阅证是否有效';
COMMENT ON COLUMN member.joined_on IS '办证日期';
COMMENT ON COLUMN member.rev IS '并发修改版本号';

COMMENT ON TABLE app_user IS '系统账号';
COMMENT ON COLUMN app_user.id IS '账号编号';
COMMENT ON COLUMN app_user.username IS '登录名，唯一';
COMMENT ON COLUMN app_user.display_name IS '显示姓名';
COMMENT ON COLUMN app_user.password_hash IS 'BCrypt 密码摘要';
COMMENT ON COLUMN app_user.role_code IS '所属角色代码';
COMMENT ON COLUMN app_user.member_id IS '绑定的读者编号，可为空且不可重复绑定';
COMMENT ON COLUMN app_user.active IS '账号是否启用';
COMMENT ON COLUMN app_user.auth_version IS '凭据版本号，变更后旧会话失效';
COMMENT ON COLUMN app_user.created_at IS '开户时间';

COMMENT ON TABLE audit_log IS '操作日志';
COMMENT ON COLUMN audit_log.id IS '日志编号';
COMMENT ON COLUMN audit_log.actor_id IS '操作账号编号';
COMMENT ON COLUMN audit_log.actor_name IS '操作人姓名快照';
COMMENT ON COLUMN audit_log.operation IS '业务动作';
COMMENT ON COLUMN audit_log.target IS '操作对象摘要';
COMMENT ON COLUMN audit_log.created_at IS '记录时间';

COMMENT ON TABLE book IS '图书书目';
COMMENT ON COLUMN book.id IS '书目编号';
COMMENT ON COLUMN book.isbn IS '国际标准书号，可为空';
COMMENT ON COLUMN book.title IS '书名';
COMMENT ON COLUMN book.author IS '作者或编者';
COMMENT ON COLUMN book.publisher IS '出版社';
COMMENT ON COLUMN book.category IS '图书类别';
COMMENT ON COLUMN book.shelf IS '默认书架位置';
COMMENT ON COLUMN book.created_at IS '建档时间';
COMMENT ON COLUMN book.rev IS '并发修改版本号';

COMMENT ON TABLE copy IS '馆藏复本，一册一码';
COMMENT ON COLUMN copy.id IS '复本编号';
COMMENT ON COLUMN copy.book_id IS '所属书目编号';
COMMENT ON COLUMN copy.barcode IS '馆藏码，唯一';
COMMENT ON COLUMN copy.state IS '状态，AVAILABLE 在架、ON_LOAN 在借、REPAIR 维修、RETIRED 注销';
COMMENT ON COLUMN copy.created_at IS '入库时间';

COMMENT ON TABLE loan IS '借阅与归还记录';
COMMENT ON COLUMN loan.id IS '借阅单编号';
COMMENT ON COLUMN loan.copy_id IS '馆藏复本编号';
COMMENT ON COLUMN loan.member_id IS '借书人编号';
COMMENT ON COLUMN loan.borrowed_at IS '借出时间';
COMMENT ON COLUMN loan.due_date IS '当前应还日期';
COMMENT ON COLUMN loan.renewed IS '已续借次数';
COMMENT ON COLUMN loan.returned_at IS '归还时间，未归还时为空';
COMMENT ON COLUMN loan.issued_by IS '借出经办账号编号';
COMMENT ON COLUMN loan.received_by IS '归还经办账号编号';
COMMENT ON COLUMN loan.open_copy_id IS '在借复本唯一键，归还后置空';

COMMENT ON TABLE reading_event IS '阅读活动';
COMMENT ON COLUMN reading_event.id IS '活动编号';
COMMENT ON COLUMN reading_event.title IS '活动标题';
COMMENT ON COLUMN reading_event.kind IS '活动类别';
COMMENT ON COLUMN reading_event.location IS '活动地点';
COMMENT ON COLUMN reading_event.host IS '主持人或负责人';
COMMENT ON COLUMN reading_event.starts_at IS '开始时间';
COMMENT ON COLUMN reading_event.ends_at IS '结束时间';
COMMENT ON COLUMN reading_event.capacity IS '人数上限';
COMMENT ON COLUMN reading_event.description IS '活动说明';
COMMENT ON COLUMN reading_event.state IS '草稿、待审、已发布、已驳回、已取消或已结束';
COMMENT ON COLUMN reading_event.creator_id IS '创建账号编号';
COMMENT ON COLUMN reading_event.rev IS '并发修改版本号';

COMMENT ON TABLE signup IS '活动报名与签到';
COMMENT ON COLUMN signup.id IS '报名编号';
COMMENT ON COLUMN signup.event_id IS '参加的活动编号';
COMMENT ON COLUMN signup.member_id IS '报名读者编号，同一场次不可重复';
COMMENT ON COLUMN signup.registered_at IS '报名时间';
COMMENT ON COLUMN signup.checked_at IS '签到时间，未签到时为空';

COMMENT ON TABLE flow_template IS '审批流程模板';
COMMENT ON COLUMN flow_template.id IS '模板编号';
COMMENT ON COLUMN flow_template.name IS '模板名称';
COMMENT ON COLUMN flow_template.purpose IS '用途，EVENT 活动或 FORM 表单';
COMMENT ON COLUMN flow_template.nodes IS '顺序审批节点配置 JSON';
COMMENT ON COLUMN flow_template.enabled IS '模板是否启用';
COMMENT ON COLUMN flow_template.rev IS '模板版本号';

COMMENT ON TABLE form_def IS '在线表单定义';
COMMENT ON COLUMN form_def.id IS '表单编号';
COMMENT ON COLUMN form_def.name IS '表单名称';
COMMENT ON COLUMN form_def.description IS '表单说明';
COMMENT ON COLUMN form_def.fields_json IS '字段及校验规则 JSON';
COMMENT ON COLUMN form_def.flow_id IS '关联流程模板编号，可为空';
COMMENT ON COLUMN form_def.published IS '是否已发布';
COMMENT ON COLUMN form_def.rev IS '表单版本号';
COMMENT ON COLUMN form_def.updated_at IS '最近更新时间';

COMMENT ON TABLE form_entry IS '在线表单填报记录';
COMMENT ON COLUMN form_entry.id IS '填报编号';
COMMENT ON COLUMN form_entry.form_id IS '表单编号';
COMMENT ON COLUMN form_entry.form_name IS '提交时的表单名称';
COMMENT ON COLUMN form_entry.form_rev IS '提交时的表单版本';
COMMENT ON COLUMN form_entry.fields_json IS '提交时的字段快照 JSON';
COMMENT ON COLUMN form_entry.answers_json IS '填报答案 JSON';
COMMENT ON COLUMN form_entry.state IS '已提交、审批中、已通过、已驳回或已撤回';
COMMENT ON COLUMN form_entry.creator_id IS '填报账号编号';
COMMENT ON COLUMN form_entry.created_at IS '提交时间';

COMMENT ON TABLE flow_instance IS '流程实例与当前待办';
COMMENT ON COLUMN flow_instance.id IS '实例编号';
COMMENT ON COLUMN flow_instance.template_id IS '流程模板编号';
COMMENT ON COLUMN flow_instance.template_rev IS '发起时的模板版本';
COMMENT ON COLUMN flow_instance.flow_name IS '流程名称快照';
COMMENT ON COLUMN flow_instance.title IS '待办标题';
COMMENT ON COLUMN flow_instance.purpose IS '业务类型，EVENT 活动或 FORM 表单';
COMMENT ON COLUMN flow_instance.object_id IS '关联活动或填报记录的编号';
COMMENT ON COLUMN flow_instance.nodes IS '审批节点快照 JSON';
COMMENT ON COLUMN flow_instance.step_no IS '当前节点序号';
COMMENT ON COLUMN flow_instance.assigned_role IS '当前受理角色代码';
COMMENT ON COLUMN flow_instance.state IS '审批中、已通过、已驳回或已撤回';
COMMENT ON COLUMN flow_instance.initiator_id IS '发起账号编号';
COMMENT ON COLUMN flow_instance.created_at IS '发起时间';
COMMENT ON COLUMN flow_instance.finished_at IS '办结时间';
COMMENT ON COLUMN flow_instance.payload IS '业务内容快照 JSON';
COMMENT ON COLUMN flow_instance.allow_self IS '当前节点是否允许发起人自审';

COMMENT ON TABLE flow_history IS '流程处理历史';
COMMENT ON COLUMN flow_history.id IS '历史记录编号';
COMMENT ON COLUMN flow_history.instance_id IS '所属流程实例编号';
COMMENT ON COLUMN flow_history.step_no IS '办理节点序号';
COMMENT ON COLUMN flow_history.node_name IS '办理节点名称';
COMMENT ON COLUMN flow_history.action IS '审批动作';
COMMENT ON COLUMN flow_history.actor_id IS '办理账号编号';
COMMENT ON COLUMN flow_history.comment_text IS '处理意见';
COMMENT ON COLUMN flow_history.created_at IS '操作时间';

COMMENT ON TABLE install_info IS '数据库安装信息';
COMMENT ON COLUMN install_info.id IS '单例编号，固定为 1';
COMMENT ON COLUMN install_info.demo IS '是否使用演示模式，防止混用环境';
COMMENT ON COLUMN install_info.installed_at IS '首次初始化时间';
