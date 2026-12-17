# 仓库库存管理系统设计与答辩要点

## 1. 为什么出库需要行锁

出库审核不是单纯的 `UPDATE products SET current_stock = current_stock - ?`。如果两个请求同时审核两张库存都为 10 的出库单，各自出库 8：

1. 两个事务都读到库存 10。
2. 两个事务都认为库存充足。
3. 如果直接更新，可能发生覆盖写，或者把库存扣成负数。

本项目的处理方式：

```sql
SELECT ...
  FROM products
 WHERE id = ?
   FOR UPDATE
```

`OutboundService.approve()` 在 `@Transactional` 事务中执行以下步骤：

1. 使用 `findByIdForUpdate()` 锁定出库单主表，防止同一张单据被并发重复审核。
2. 将明细按商品 ID 升序排列，依次锁定商品行。固定加锁顺序用于避免两张包含多个相同商品的单据交叉等待。
3. 在锁内读取最新已提交库存，调用 `Product.decreaseStock()` 校验并扣减。
4. 更新商品库存，写入 `stock_movements`，更新单据为 `APPROVED`。
5. 任意商品库存不足时抛出 `BusinessException`，事务回滚此前所有更新。

并发测试 `WarehouseFlowIntegrationTest.concurrentOutboundApprovalHonorsRowLockAndStockCheck` 使用两个线程同时审核两张各出库 8、初始库存为 10 的单据，验证最终只有一张审核成功，库存为 2，且仅生成一条出库流水。

## 2. 为什么主表与明细表必须同事务

单据主表和明细表在业务上是一个整体：

- 登记入库单时，主表记录供应商、状态、制单人，明细记录商品、数量和单价。如果主表插入成功而某条明细失败，就会留下无法解释的空单。
- 审核入库单时，需要同时完成主表状态、商品库存、库存流水三处变更。如果状态已经变为已审核，但库存没有增加，账实立即不一致。
- 审核出库单时，明细中任意商品库存不足，整张单据都不能生效，不能出现“第一个商品扣了、第二个商品失败”的半成功状态。
- 盘点审核需要同时更新盘点单状态、盘点明细差异、商品库存与盘盈/盘亏流水。

因此：

- `create()` 中主表与全部明细处于同一个 `@Transactional` 事务。
- `approve()` 中主表状态、每个商品库存和每条库存流水处于同一个事务。
- `cancel()` 中撤销状态、反向库存和冲回流水处于同一个事务。

Spring 默认只对运行时异常回滚。`BusinessException` 继承 `RuntimeException`，所以库存不足、状态冲突、商品不存在等异常都会触发事务回滚。

## 3. 为什么表现层不应直接调用 DAO

如果 Controller 直接调用 Repository，会带来四个问题：

1. **业务规则分散**：库存是否充足、单据是否可审核、商品是否可归档等规则会散落在各个接口中，容易出现接口之间口径不一致。
2. **事务边界错误**：Controller 直接拼装多个 DAO 调用时，很难保证主表、明细、库存、流水在同一事务中完成。
3. **绕过领域模型**：如果表现层直接执行库存更新 SQL，`Product` 实体中的库存不变量会被绕过。
4. **难以测试和复用**：同一业务被 Web、定时任务、初始化任务复用时，必须重复编写规则。

本项目的分层边界：

```text
Controller  只接收参数、触发校验、调用 Service、返回 Result
Service     业务规则、状态机、事务、行锁、调用 AlertService、抛出 BusinessException
Repository  只做参数化 SQL、动态查询、结果集映射
Model       Product 封装库存变化；其余记录模型保持不可变
```

`LayeredArchitectureTest` 会读取 Controller、Service、Repository 源码并验证：

- Controller 源码中不出现 `.repository.` 依赖，并且必须依赖 `.service.`。
- Service 不依赖 `.controller.`。
- Repository 不依赖 `.service.` 或 `.controller.`。
- `Product` 没有公开的库存 setter。

## 4. 库存模型如何防止外部直接改库存

`Product` 类字段 `currentStock` 和 `unitCost` 是私有的，没有 `setCurrentStock()`、`setUnitCost()`。所有变更只能调用：

- `increaseStock(quantity, inboundUnitCost)`
- `decreaseStock(quantity)`
- `ensureCanDecrease(quantity)`
- `reconcileTo(actualQuantity)`

这样无论调用方来自入库、出库还是盘点，都必须满足同一组不变量：

- 库存数量不能小于 0。
- 入库和出库数量必须大于 0。
- 入库单价、安全库存不能小于 0。
- 盘点实盘数量不能小于 0。
- 有库存的商品不能归档删除。

入库使用移动加权平均法：

```text
新单位成本 = (原库存 × 原单位成本 + 入库数量 × 入库单价)
             ÷ (原库存 + 入库数量)
```

出库不改变移动平均单位成本；库存流水记录出库当时的单位成本，用于计算库存金额和报表金额。已审核入库单撤销时，库存数量按当前移动平均成本冲回，不重算更早批次的历史成本。

## 5. 单据状态机

### 入库单和出库单

```text
DRAFT --审核--> APPROVED --撤销--> CANCELLED
  |
  +--撤销--> CANCELLED
```

- 非 `DRAFT` 状态不能审核。
- `DRAFT` 撤销不改变库存。
- `APPROVED` 撤销执行反向库存变更和冲回流水。
- `CANCELLED` 不能重复撤销。

### 盘点单

```text
DRAFT --审核--> APPROVED
  |
  +--撤销--> CANCELLED
```

已审核盘点单不允许撤销。原因是盘点会把库存直接校准到实盘值，如果后续已经发生出入库，再撤销盘点会覆盖后续业务结果。

### 条件更新兜底

Repository 的审核和撤销 SQL 都带状态条件，例如：

```sql
UPDATE inbound_orders
   SET status = 'APPROVED', audited_by = ?, audited_at = ?
 WHERE id = ? AND status = 'DRAFT'
```

Service 根据受影响行数判断是否发生状态变化。即使主表行锁之外的调用路径出现并发冲突，也不会重复入账。

## 6. 业务异常统一处理

- 业务层直接抛出 `BusinessException`，例如“库存不足”“商品编码已存在”“只有待审核单据可以审核”。
- `BusinessException` 可携带 `HttpStatus`，不存在资源返回 404，状态冲突返回 409，普通业务校验返回 400。
- Bean Validation 错误、JSON 格式错误、参数类型错误、数据库完整性冲突分别由 `GlobalExceptionHandler` 统一转换。
- Controller 不编写业务 `try/catch`，只返回 `Result.ok(...)`；异常路径全部由全局处理器提示。

统一响应：

```json
{
  "success": false,
  "message": "商品【通用变频器】库存不足：当前 6 台，需要 8 台",
  "data": null
}
```

## 7. 库存预警算法

每次库存相关业务提交后以及定时任务中执行扫描：

```text
缺口 = 安全库存 - 当前库存
建议补货量 = 2 × 安全库存 - 当前库存
```

例如安全库存 50、当前库存 35：

- 缺口为 15。
- 建议补货量为 65，补货后库存为 100，恢复至两倍安全库存。

预警表对 `product_id` 唯一约束，每个商品只保留一条记录：

- 第一次低库存：插入 `OPEN`。
- 持续低库存：更新当前库存、缺口和建议数量。
- 库存恢复：状态改为 `RESOLVED` 并记录解决时间。
- 再次低库存：原记录重新置为 `OPEN`。

## 8. 盘点差异设计

创建盘点单时记录商品的账面快照和实盘数量：

```text
差异 = 实盘数量 - 账面数量
```

审核时不能直接相信创建时的旧快照，而是重新按商品 ID 顺序加行锁：

1. 读取加锁后的最新账面库存。
2. 重新计算差异并更新盘点明细。
3. 调用 `Product.reconcileTo()` 把库存校准为实盘数量。
4. 差异为正写 `STOCKTAKE_GAIN`（盘盈），为负写 `STOCKTAKE_LOSS`（盘亏）。

这样避免“创建盘点单后、审核盘点单前又发生出入库”导致按过期快照覆盖库存。

## 9. 库存流水与报表口径

流水类型：

| 类型 | 方向 | 说明 |
| --- | --- | --- |
| `INITIAL` | IN | 新建商品时的期初库存 |
| `INBOUND` | IN | 入库单审核 |
| `OUTBOUND` | OUT | 出库单审核 |
| `INBOUND_REVERSAL` | OUT | 已审核入库单撤销冲回 |
| `OUTBOUND_REVERSAL` | IN | 已审核出库单撤销补回 |
| `STOCKTAKE_GAIN` | IN | 盘盈调整 |
| `STOCKTAKE_LOSS` | OUT | 盘亏调整 |

月报按以下公式：

```text
期初 = 月初之前的 IN 合计 - OUT 合计
本期入库 = 当月 IN 合计
本期出库 = 当月 OUT 合计
期末 = 期初 + 本期入库 - 本期出库
库存金额 = 期末数量 × 当前移动平均单位成本
```

这使报表与库存流水严格可追溯：报表中任意变化都能在流水中找到对应业务单据。

## 10. 测试策略

### 领域单元测试

`ProductTest` 不启动 Spring，只测试领域规则：

- 移动加权平均成本计算。
- 零库存首次入库。
- 库存不足时不修改原库存。
- 盘盈/盘亏差异符号。
- 低库存判断与归档限制。
- 非法参数拒绝。

### 集成测试

`AuthIntegrationTest` 使用独立的 MySQL 测试数据库 `warehouse_inventory_test` 和 MockMvc：

- 注册账号并验证密码只以加盐 PBKDF2 摘要保存。
- 会话表只保存令牌的 SHA-256 摘要，7 天后过期。
- 验证错误密码、重复用户名、非法用户名、短密码和两次密码不一致。
- 验证登录、`/api/auth/me`、受保护业务接口、退出登录和旧令牌失效。
- 验证演示管理员初始化的幂等性。
- 验证随机盐、密码匹配和令牌工具。

`WarehouseFlowIntegrationTest` 使用独立的 MySQL 测试数据库 `warehouse_inventory_test`，真实执行 MySQL 事务、行锁与 SQL：

- 商品编码大小写冲突和归档规则。
- 入库审核、流水、撤销冲回。
- 多明细出库中最后一条库存不足时整单回滚。
- 两个线程并发出库，验证行锁和库存校验。
- 出库撤销后的库存与预警刷新。
- 盘盈/盘亏审核。
- 预警创建、恢复、重新打开。
- 流水筛选与分页。
- 跨月流水、期初/入库/出库/期末/金额报表。
- 仪表盘聚合。

### 接口和架构测试

- `ApiContractIntegrationTest` 使用 MockMvc 走通全部 Controller 路由和异常响应。
- `LayeredArchitectureTest` 验证分层依赖方向和商品库存封装。

当前行覆盖率为 **89.29%**，分支覆盖率为 **64.77%**，`pom.xml` 中的 JaCoCo `check` 规则要求行覆盖率至少 **60%**，低于门槛会导致 `mvn verify` 失败。

## 11. 登录与会话设计

### 密码存储

`PasswordUtil` 使用 JDK 自带的 `PBKDF2WithHmacSHA256`：

```text
算法：PBKDF2WithHmacSHA256
迭代次数：120000
摘要长度：256 bit
盐：每账号随机 16 字节
```

数据库只保存 `password_salt` 和 `password_hash`。验证密码时重新计算摘要，并使用 `MessageDigest.isEqual` 做常量时间比较；签名相同的密码因随机盐不同也会得到不同摘要。

### 会话令牌

登录或注册成功后：

1. 使用 `SecureRandom` 生成 32 字节随机令牌，以 Base64URL 无填充格式返回给客户端。
2. 对原始令牌计算 SHA-256，只把 64 位十六进制摘要写入 `user_sessions.token_hash`。
3. 会话关联 `app_users.id`，保存创建时间和 7 天后的过期时间。
4. 客户端通过 `Authorization: Bearer <token>` 或 `X-Session-Token` 发送原始令牌。
5. 拦截器对令牌重新计算 SHA-256 并查询未过期会话，不通过直接比较原始令牌。

即使数据库中的会话摘要泄露，也不能直接作为登录令牌使用。

### 接口保护与表现层处理

`WebConfig` 将 `AuthInterceptor` 注册到 `/api/**`，只排除：

- `POST /api/auth/login`
- `POST /api/auth/register`

拦截器校验失败时返回 HTTP 401 和统一的 `Result.fail(...)` JSON，不进入 Controller。校验成功后把当前用户和当前令牌写入 Request 属性，供：

- `GET /api/auth/me` 返回当前用户。
- `POST /api/auth/logout` 删除当前会话。
- 前端从登录响应读取用户显示名称，作为新建单据、审核和撤销的操作人。

前端在 `localStorage` 保存令牌，启动时调用 `/api/auth/me` 恢复用户信息；任意业务请求收到 401 时清除本地令牌并立即切回登录页面。

### 注册登录页面

- 登录/注册在同一个账号入口内通过分段标签切换。
- 注册表单包含显示名称、用户名、密码和确认密码。
- 登录页提供演示账号填入按钮，演示账号仅在系统中没有任何用户时创建。
- 注册成功后自动创建会话并进入当前页面，无需再次登录。
- 顶栏显示当前用户，点击用户区域调用退出接口并返回登录页。
