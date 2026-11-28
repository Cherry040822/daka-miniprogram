# 双人打卡小程序 · 部署与联调

## 一、项目结构

```
打卡记录/
├── Dockerfile                 云托管构建入口（指向 server/）
├── container.config.json      云托管容器配置
├── server/                    Spring Boot 后端
│   ├── src/main/java/com/daka/
│   │   ├── domain/            5 张表实体
│   │   ├── repo/              JPA 仓储
│   │   ├── service/           业务逻辑 + 每日结算定时任务
│   │   ├── web/               REST 接口
│   │   └── dto/               请求/响应结构
│   └── pom.xml
└── miniprogram/               微信小程序
    ├── app.js / app.json / app.wxss
    ├── utils/request.js       云托管 callContainer 封装
    └── pages/                 7 个页面
```

## 二、核心业务规则（已实现并测试）

| 规则 | 实现 |
|---|---|
| 两个角色 | `CHECKER` 打卡者 / `SUPERVISOR` 监管者，注册时选定 |
| 两两绑定 | 一方发起 → 另一方确认 → `ACTIVE`；一个打卡者只能绑一个监管者 |
| 正式打卡 | 只能打当天，时间由服务端生成，前端无法传入或篡改 |
| 补卡 | 只能补过去日期；补卡记为 `MAKEUP`，**不算正式打卡**；同日已有正式打卡则禁止补卡 |
| 漏卡统计 | 每个打卡项独立统计：应打卡天数 / 已打卡 / 漏卡 / 漏后已补 / 漏未补 |
| 日报 | 每天 00:05 自动结算前一天，监管者在小程序内查看 |

## 三、后端部署

### 1. 本地跑通（可选，验证用）

```bash
cd server
mvn spring-boot:run          # 默认 8080，H2 内存库，重启数据清空
```

本地调试接口时，用请求头 `X-Debug-Openid: 任意字符串` 模拟微信身份：

```bash
curl http://localhost:8080/api/user/me -H "X-Debug-Openid: test1"
```

### 2. 部署到云托管（已完成）

当前状态：

| 项 | 值 |
|---|---|
| GitHub 仓库 | https://github.com/Cherry040822/daka-miniprogram （public） |
| 云托管服务 | `springboot-yqei` |
| 环境 | `prod-d1g469fl7e4a47b2a` |
| 线上版本 | `springboot-yqei-002` |
| 公网域名 | https://springboot-yqei-356168-9-1543981963.sh.run.tcloudbase.com |
| 数据库内网地址 | `10.32.109.77:3306`（MySQL 5.7） |

**自动构建已生效**：云托管已在仓库中注册 Webhook（`webhook.tcloudbase.com`，监听 `push`）。
以后直接 `git push` 到 `main`，云托管会自动拉代码、构建镜像、部署。

```bash
git add .
git commit -m "你的改动"
git push
# 之后去云托管「部署发布」页看构建进度即可
```

**环境变量**（云托管控制台 → 服务 → 服务设置 → 环境变量）：

| 变量名 | 值 |
|---|---|
| `MYSQL_ADDRESS` | `10.32.109.77:3306` |
| `MYSQL_USERNAME` | `root` |
| `MYSQL_PASSWORD` | 你的数据库密码 |
| `MYSQL_DATABASE` | `daka` |
| `SPRING_PROFILES_ACTIVE` | `prod` |

**建表**：启动时 JPA `ddl-auto: update` 自动建 5 张表，无需手动执行 SQL。

### 3. 验证服务是否起来

```bash
curl https://你的域名/api/user/me -H "X-Debug-Openid: test1"
# 返回 {"code":401,...} 说明服务通、鉴权生效
```

## 四、小程序配置

### 1. 需要改的地方（只有一处）

[app.js](file:///Users/hq/Documents/打卡记录/miniprogram/app.js) 里的云托管环境与服务名：

```js
globalData: {
  env: 'prod-d1g469fl7e4a47b2a',   // 你的云托管环境 ID
  service: 'springboot-yqei'        // 你的云托管服务名
}
```

默认已按你提供的值填好。

### 2. 打开项目

微信开发者工具 → 导入项目 → 目录选 `miniprogram` → AppID 填 `wx022bb8cd9b7859ac`。

**注意**：`wx.cloud.callContainer` 需要基础库 2.23.0+，且必须在**小程序后台开通云托管**并关联该服务，否则调用会失败。开发者工具里可先勾选「不校验合法域名」。

### 3. 注册两个账号

1. 手机 A 打开小程序 → 填昵称 → 选「打卡者」→ 进入
2. 手机 B 打开小程序 → 填昵称 → 选「监管者」→ 进入
3. 任一方在「配对绑定」页复制自己的**身份码**发给对方
4. 对方粘贴身份码 → 发送绑定申请 → 原方在「待我确认」里点同意

> 数据库里残留了几条 openid 为 `p2-c` / `p2-s` / `deploy-checker-001` 的验证数据，
> 不影响正常使用。需要清空可在 MySQL 客户端连 `10.32.109.77:3306` 执行
> `DELETE FROM daka_record; DELETE FROM daka_item; DELETE FROM binding; DELETE FROM daily_report; DELETE FROM app_user;`

## 五、页面说明

| 页面 | 打卡者 | 监管者 |
|---|---|---|
| 今日 | 看到自己的打卡项，点击打卡 | 看到对方今日进度与明细 |
| 日历 | 看自己的打卡日历 + 补卡 | 看对方的日历（只读） |
| 统计 | 自己的逐项漏卡统计 | 对方的逐项漏卡统计 |
| 日报 | 自己的历史日报 | 对方的历史日报 + 手动补结算 |

## 六、接口清单

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/user/login` | 登录/注册（openid 来自请求头） |
| GET | `/api/user/me` | 当前用户与绑定状态 |
| GET | `/api/user/bind/pending` | 待我确认的绑定 |
| POST | `/api/user/bind/invite` | 发起绑定 |
| POST | `/api/user/bind/confirm` | 确认/拒绝绑定 |
| GET | `/api/item` | 打卡项列表（监管者传 `target`） |
| POST/PUT/DELETE | `/api/item`、`/api/item/{id}` | 打卡项增改删 |
| POST | `/api/check` | 正式打卡 |
| POST | `/api/check/makeup` | 补卡 |
| GET | `/api/check/day?date=` | 某天记录 |
| GET | `/api/check/calendar?month=` | 月历视图 |
| GET | `/api/stats?start=&end=` | 统计（含逐项漏卡） |
| GET | `/api/report/supervised` | 监管者看日报 |
| GET | `/api/report/mine` | 打卡者看自己日报 |
| POST | `/api/report/settle?date=` | 手动结算某天（测试/补历史） |

## 七、本地自测结果

后端已通过 31 项端到端接口测试，覆盖注册、绑定、打卡项、打卡、补卡、统计、日历、监管者视角、日报、鉴权，全部 PASS。
关键口径已验证：`漏卡数 = 漏后已补 + 漏未补`，补卡不替代正式打卡，打卡时间不接受前端传入。

## 八、还没做的（等你确认后再加）

以下是你提到"稍后补充"或我按需留空的部分：

1. **微信订阅消息推送**：日报生成后主动推给监管者（需要在小程序后台申请订阅消息模板，用户授权后才能发）
2. **打卡照片**：需要额外开通对象存储
3. **点赞/留言互动**
4. **提醒功能**：对方当天没打卡时催一下
5. **角色变更**：目前角色注册后固定，如需更换要加接口

## 九、常见问题

**Q：小程序提示"网络异常"？**
先确认 `app.js` 里的 `env` 和 `service` 是否正确，以及云托管服务是否在运行。

**Q：日报一直不出现？**
定时任务是每天 00:05 结算前一天。想立刻看效果，用监管者身份在日报页点「补结算」。

**Q：数据表没自动创建？**
确认 `SPRING_PROFILES_ACTIVE=prod` 已生效，且数据库账号有建表权限。

**Q：云托管冷启动慢？**
`container.config.json` 里 `minNum: 0`，没有请求时会缩到 0 实例。想常驻可改为 `minNum: 1`（会产生费用）。
