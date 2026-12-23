# 青禾书屋

乡村公益书屋图书借阅与阅读活动管理系统。前后端分离，Spring Boot 3.5、Java 17、Vue 3、TypeScript、H2 / PostgreSQL。

![工作台](docs/dashboard.png)

## 本机试用

在项目根目录打开两个终端。Windows 下使用 PowerShell，需 JDK 17 或更高版本和 Node.js 22.12+。

```powershell
cd backend
$env:ROOM_DEMO="true"
./mvnw.cmd spring-boot:run
```

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev -- --port 5417
```

打开 [本地书屋](http://127.0.0.1:5417/)，点击演示身份。演示账号为 `admin`、`librarian`、`volunteer`、`reader`，仅演示模式使用密码 `Read@2026!`。正式环境请设置 `ROOM_ADMIN_PASSWORD`，使用独立数据库并保持 `ROOM_DEMO=false`。

## 功能

- 书目与复本、馆藏码、借阅证、借出、归还、续借、逾期提醒与报表导出。
- 阅读活动策划、逐级审批、限额报名、签到与名单导出。
- 自定义表单、流程模板、权限管理、代码生成、审计记录与借阅规则。
- 读者通过绑定的借阅证自助查看借阅、续借、报名和在线填表。

![借书登记](docs/borrow.png)

## 验证

后端运行 `./mvnw test`，前端运行 `npm run build`。浏览器测试会写入演示数据，请在独立测试库运行。
