# 仓序 · 仓库库存管理系统

面向中小型制造企业与商贸企业的仓库库存管理系统，覆盖账号注册登录、商品档案、采购入库、领用出库、库存盘点、低库存预警、补货建议、库存流水和月度进销存报表。项目采用 **Spring Boot 3.2 + Java 17 + Spring JDBC + MySQL 8.0 + 原生 HTML/CSS/JS**，严格按表现层、业务逻辑层、数据访问层组织代码。

## 页面预览

<p>
  <img src="docs/screenshots/login.png" alt="登录页面" width="49%">
  <img src="docs/screenshots/register.png" alt="注册页面" width="49%">
</p>

![库存运营概览](docs/screenshots/dashboard.png)

![商品档案](docs/screenshots/products.png)

![库存流水](docs/screenshots/movements.png)

![月度进销存报表](docs/screenshots/reports.png)

<p>
  <img src="docs/screenshots/mobile-dashboard.png" alt="移动端仪表盘" width="280">
  <img src="docs/screenshots/mobile-navigation.png" alt="移动端导航" width="280">
</p>

## 功能清单

1. **注册与登录**：支持账号注册、密码登录、会话恢复和退出登录；除登录注册外，所有 `/api/**` 接口均要求有效会话令牌。
2. **商品档案管理**：维护商品编码、名称、规格、单位、安全库存、当前库存和单位成本；支持查询、新增、修改、归档删除与恢复。
3. **商品编码唯一性**：业务层先做忽略大小写的唯一性校验，数据库 `products.code` 唯一约束兜底，并将编码统一规范为大写。
4. **入库单管理**：登记入库单主表与商品明细，支持审核入账和撤销；已审核入库单撤销时反向扣减库存并写入冲回流水。
5. **出库单管理**：登记与审核出库单；登记时预校验库存，审核时使用 `SELECT ... FOR UPDATE` 行锁再次校验，库存不足抛出业务异常并整单回滚。
6. **库存预警与补货建议**：定时任务与业务操作后自动扫描低库存商品，生成库存缺口和建议补货量；库存恢复后自动关闭预警，再次低于安全库存时重新打开。
7. **库存盘点**：录入实盘数量，自动生成盘点差异表；审核时以最新账面库存重新计算差异、校准库存，并写入盘盈或盘亏流水。
8. **库存流水查询**：支持按商品、业务类型、起止日期筛选，按时间倒序分页返回，记录变动前后库存、单位成本、金额和关联单号。
9. **月度进销存报表**：按商品汇总期初库存、本期入库、本期出库、期末库存和库存金额，支持导出 CSV。
10. **运营仪表盘**：展示在库商品数、库存总量、库存金额、低库存数量、近 6 个月出入库趋势、最近流水、待审核单据和预警清单。

## 快速启动

环境要求：JDK 17、Maven 3.9+、MySQL 8.0 服务已启动。

```powershell
cd D:\code\JAVA\warehouse-inventory
mvn "-Dmaven.repo.local=C:/Users/Jason/.m2/repository" spring-boot:run
```

访问地址：<http://localhost:8090>

默认数据源配置：

```yaml
url: jdbc:mysql://localhost:3306/warehouse_inventory?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
username: root
password: 123456
```

可以通过环境变量覆盖连接信息，不需要修改源码：

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/warehouse_inventory?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "123456"
mvn "-Dmaven.repo.local=C:/Users/Jason/.m2/repository" spring-boot:run
```

首次启动时会自动建表并写入演示数据。如系统中还没有任何账号，会创建演示管理员：

| 用户名 | 密码 | 显示名称 | 角色 |
| --- | --- | --- | --- |
| `admin` | `admin123` | 仓库管理员 | `ADMIN` |

也可以在登录页切换到“注册”创建普通操作员账号，注册成功后自动登录。MySQL 数据库名为 `warehouse_inventory`，首次启动会自动创建数据库和数据表，并写入 7 种商品、已审核和待审核的入库/出库单、一张待审核盘点单以及 2 条低库存预警。

打包运行：

```powershell
mvn "-Dmaven.repo.local=C:/Users/Jason/.m2/repository" clean verify
java -jar target/warehouse-inventory.jar
```

临时修改端口或连接另一个 MySQL 数据库：

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/warehouse_inventory_e2e?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "123456"
java -jar target/warehouse-inventory.jar --server.port=8091
```

## 三层架构

```text
src/main/java/com/warehouse/inventory
├─ controller      表现层：REST 接口、参数校验、请求分发
├─ service         业务层：业务规则、状态机、事务边界、行锁、异常抛出
├─ repository      数据访问层：JdbcTemplate、动态条件查询、FOR UPDATE 行锁
├─ model           领域模型与数据记录：Product、AppUser、单据、明细、流水、预警
├─ dto             请求与响应 DTO
├─ common          统一响应、分页、密码哈希、令牌工具、JDBC 主键工具
├─ exception       业务异常与全局异常处理
└─ config          AuthInterceptor、WebConfig、定时任务、演示数据初始化
```

依赖方向固定为：

```text
Controller -> Service -> Repository -> MySQL 8.0
     |            |
     +------ DTO / Model
```

- Controller 只调用 Service，不直接依赖 Repository；`LayeredArchitectureTest` 会扫描源码验证这一约束。
- Service 负责全部业务规则、状态变更与事务边界，不依赖 Controller。
- Repository 只负责 SQL 与结果映射，不依赖 Service 或 Controller。
- `AuthInterceptor` 拦截 `/api/**`，只放行登录和注册接口；认证通过后把当前用户写入请求上下文。
- 业务异常统一使用 `BusinessException` 抛出，由 `GlobalExceptionHandler` 转换为统一的 `{"success": false, "message": "..."}` 响应。

核心约束和答辩说明见 [docs/DESIGN_NOTES.md](docs/DESIGN_NOTES.md)。

## 核心业务设计

### 登录、注册与会话

- 注册时校验用户名格式、密码长度、两次密码一致性，并将用户名统一转为小写；`app_users.username` 唯一约束兜底。
- 密码使用 JDK 内置 `PBKDF2WithHmacSHA256` 计算摘要，迭代 120,000 次，每个账号使用 16 字节随机盐，不保存明文密码。
- 登录成功后生成 32 字节随机令牌，客户端通过 `Authorization: Bearer <token>` 或 `X-Session-Token` 发送。
- 数据库 `user_sessions` 只保存令牌的 SHA-256 摘要，不保存原始令牌；会话默认有效期 7 天。
- 前端将令牌保存在 `localStorage`，刷新页面时通过 `/api/auth/me` 恢复登录状态；任意接口返回 401 时自动清除会话并回到登录页。
- 退出登录调用 `/api/auth/logout` 删除服务端会话，旧令牌立即失效。
- 新建单据、审核、撤销等操作的操作人自动取当前登录用户的显示名称，不再使用硬编码操作人。

### 商品实体封装库存

`Product` 的 `currentStock` 与 `unitCost` 没有公开 setter，库存只能通过以下领域方法改变：

- `increaseStock(quantity, inboundUnitCost)`：入库增加库存，并按移动加权平均法更新单位成本。
- `decreaseStock(quantity)`：校验库存充足后扣减。
- `reconcileTo(actualQuantity)`：盘点时校准到实盘数量并返回带符号差异。
- `archive()`：库存不为 0 时拒绝删除商品档案。

### 单据状态

```text
入库单 / 出库单：DRAFT --审核--> APPROVED --撤销--> CANCELLED
                    |--撤销--------------------------^

盘点单：          DRAFT --审核--> APPROVED
                    |--撤销--> CANCELLED
```

- 待审核单据撤销只修改状态，不影响库存。
- 已审核入库单撤销会扣回库存；若商品已被后续业务消耗导致库存不足，撤销失败并整单回滚。
- 已审核出库单撤销会补回库存。
- 已审核盘点单不允许撤销，避免覆盖后续库存业务。

### 出库行锁与事务

出库审核在 `OutboundService.approve()` 的 `@Transactional` 方法中执行：

1. `SELECT ... FOR UPDATE` 锁定出库单主表，防止重复审核。
2. 明细按商品 ID 升序排列，再逐个执行 `ProductRepository.findByIdForUpdate()`，避免多商品单据交叉等待造成死锁。
3. 调用 `Product.decreaseStock()` 校验并扣减库存。
4. 更新商品库存、写入库存流水、更新单据状态，全部处于同一事务。
5. 任意明细库存不足都会抛出 `BusinessException`，此前已执行的更新全部回滚。

### 库存预警

- 触发时机：商品新建/修改、入库审核/撤销、出库审核/撤销、盘点审核，以及每分钟定时扫描。
- 判断规则：`当前库存 < 安全库存`。
- 缺口数量：`安全库存 - 当前库存`。
- 建议补货量：`两倍安全库存 - 当前库存`，补货后恢复到两倍安全库存。
- 库存恢复到安全库存及以上时预警状态变为 `RESOLVED`；再次不足时复用原记录重新打开。

### 月度进销存报表

- 期初库存：月初之前全部流水的净入库数量。
- 本期入库：当月 `direction = IN` 的流水数量，包含期初建账、采购入库、出库撤销、盘盈调整。
- 本期出库：当月 `direction = OUT` 的流水数量，包含销售出库、入库撤销、盘亏调整。
- 期末库存：`期初 + 本期入库 - 本期出库`。
- 库存金额：`期末库存 × 当前移动平均单位成本`。报表用于当前成本口径下的库存汇总。

## 数据库设计

| 表 | 说明 |
| --- | --- |
| `app_users` | 用户账号、PBKDF2 密码摘要、随机盐、显示名称和角色 |
| `user_sessions` | 已登录会话，保存令牌摘要、用户外键和过期时间 |
| `products` | 商品档案、安全库存、当前库存、移动平均单位成本、启用状态 |
| `inbound_orders` / `inbound_order_items` | 入库单主表与商品明细 |
| `outbound_orders` / `outbound_order_items` | 出库单主表与商品明细 |
| `stocktake_orders` / `stocktake_items` | 盘点单主表与账面/实盘/差异明细 |
| `stock_movements` | 不可变库存流水，记录变动前后数量、成本、金额和关联单号 |
| `inventory_alerts` | 每个商品一条预警记录，保存缺口、建议补货量和处理状态 |

建表与索引定义位于 [schema.sql](src/main/resources/schema.sql)。所有表使用 MySQL 8.0 的 InnoDB 引擎、`utf8mb4` 字符集和 `AUTO_INCREMENT` 主键；库存流水按 `(product_id, occurred_at)`、`(business_type, occurred_at)` 和关联单号建立索引，单据按状态和创建时间建立索引。

## REST 接口

所有业务接口统一返回：

```json
{
  "success": true,
  "message": "操作成功",
  "data": {}
}
```

除 `POST /api/auth/register` 和 `POST /api/auth/login` 外，所有 `/api/**` 请求必须携带 `Authorization: Bearer <token>`；未登录或会话失效返回 HTTP 401。

| 模块 | 方法与路径 | 说明 |
| --- | --- | --- |
| 认证 | `POST /api/auth/register` | 注册账号并自动创建登录会话 |
| 认证 | `POST /api/auth/login` | 用户名密码登录 |
| 认证 | `GET /api/auth/me` | 获取当前登录用户 |
| 认证 | `POST /api/auth/logout` | 注销当前会话 |
| 商品 | `GET /api/products?keyword=&active=` | 查询商品档案 |
| 商品 | `GET /api/products/{id}` | 查询商品详情 |
| 商品 | `POST /api/products` | 新增商品，期初库存大于 0 时写入期初流水 |
| 商品 | `PUT /api/products/{id}` | 修改商品基本信息与安全库存 |
| 商品 | `DELETE /api/products/{id}` | 归档删除库存为 0 且无待审核单据的商品 |
| 商品 | `POST /api/products/{id}/restore` | 恢复已归档商品 |
| 入库 | `GET /api/inbound-orders?status=&keyword=` | 查询入库单 |
| 入库 | `GET /api/inbound-orders/{id}` | 查看入库单详情 |
| 入库 | `POST /api/inbound-orders` | 登记入库单 |
| 入库 | `POST /api/inbound-orders/{id}/approve` | 审核入库单 |
| 入库 | `POST /api/inbound-orders/{id}/cancel` | 撤销入库单 |
| 出库 | `GET /api/outbound-orders?status=&keyword=` | 查询出库单 |
| 出库 | `GET /api/outbound-orders/{id}` | 查看出库单详情 |
| 出库 | `POST /api/outbound-orders` | 登记出库单 |
| 出库 | `POST /api/outbound-orders/{id}/approve` | 审核出库单 |
| 出库 | `POST /api/outbound-orders/{id}/cancel` | 撤销出库单 |
| 盘点 | `GET /api/stocktakes?status=&keyword=` | 查询盘点单 |
| 盘点 | `GET /api/stocktakes/{id}` | 查看盘点差异 |
| 盘点 | `POST /api/stocktakes` | 创建盘点单 |
| 盘点 | `POST /api/stocktakes/{id}/approve` | 审核并调整库存 |
| 盘点 | `POST /api/stocktakes/{id}/cancel` | 撤销待审核盘点单 |
| 流水 | `GET /api/movements?productId=&businessType=&from=&to=&page=&size=` | 分页查询库存流水 |
| 预警 | `GET /api/alerts?openOnly=true` | 查询预警与补货建议 |
| 预警 | `POST /api/alerts/scan` | 立即执行一次低库存扫描 |
| 报表 | `GET /api/reports/monthly?month=YYYY-MM` | 查询月度进销存报表 |
| 仪表盘 | `GET /api/dashboard` | 查询运营概览数据 |

## 测试与覆盖率

```powershell
mvn "-Dmaven.repo.local=C:/Users/Jason/.m2/repository" verify
```

测试使用本机 MySQL 8.0 的独立数据库 `warehouse_inventory_test`，不会访问业务库 `warehouse_inventory`。如需覆盖测试连接，可设置 `TEST_DB_URL`、`DB_USERNAME`、`DB_PASSWORD`。

当前测试结果：

- **26 个测试全部通过**
- **行覆盖率 89.29%（1367 / 1531）**
- **分支覆盖率 64.77%**
- JaCoCo 在 `verify` 阶段强制检查行覆盖率不低于 **60%**

测试类：

- `ProductTest`：库存领域方法、移动加权平均成本、库存不足、盘点校准、归档约束。
- `AuthIntegrationTest`：注册密码哈希、会话持久化、登录失败与成功、令牌认证、退出失效、账号唯一性、输入校验、演示账号幂等初始化和密码工具。
- `WarehouseFlowIntegrationTest`：入库审核与撤销、出库整单回滚、双线程并发出库行锁、盘点调整、预警生命周期、流水分页筛选、月报、仪表盘。
- `ApiContractIntegrationTest`：注册获取令牌后的完整 REST 工作流、统一响应格式、参数校验、404/400/409 错误处理。
- `LayeredArchitectureTest`：Controller 不依赖 Repository、Service 不反向依赖 Controller、Repository 不依赖 Service，以及库存字段无公开 setter。

JaCoCo 报告生成在 `target/site/jacoco/index.html`。

仓库还提供基于 Chrome DevTools Protocol 的页面检查脚本，用于检查桌面/移动端布局和浏览器端完整操作流程：

```powershell
node scripts/browser-check.mjs
node scripts/browser-check.mjs --e2e --url=http://localhost:8091
```

运行前需要以 `--remote-debugging-port=9222` 启动 Chrome；默认检查会验证登录页、注册页、演示账号登录和全部业务页面；`--e2e` 需要配合上面的 8091 端口独立 MySQL 数据库使用，会先通过注册页面创建并登录新账号，再执行创建商品、入库审核、库存不足拦截、出库审核、盘点校准、预警生成和月报校验。

## 安全说明

当前实现面向课程设计与单机部署，已包含密码加盐哈希、随机会话令牌、数据库令牌摘要、会话过期和接口拦截。生产环境还应启用 HTTPS，将会话迁移到 `HttpOnly + Secure + SameSite` Cookie，并补充 CSRF 防护、登录限流、密码找回、账号锁定和更细粒度的角色权限控制。

## 目录结构

```text
warehouse-inventory/
├─ pom.xml
├─ README.md
├─ docs/
│  ├─ DESIGN_NOTES.md
│  └─ screenshots/
├─ scripts/
│  └─ browser-check.mjs
├─ src/main/java/com/warehouse/inventory/
│  ├─ controller/
│  ├─ service/
│  ├─ repository/
│  ├─ model/
│  ├─ dto/
│  ├─ common/
│  ├─ exception/
│  └─ config/
├─ src/main/resources/
│  ├─ application.yml
│  ├─ schema.sql
│  └─ static/
│     ├─ index.html
│     ├─ css/styles.css
│     └─ js/app.js
└─ src/test/java/com/warehouse/inventory/
```
