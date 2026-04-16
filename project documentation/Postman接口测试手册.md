# 银行员工培训管理系统 - Postman接口测试手册

**基础URL**: `http://localhost:8888`  
**认证方式**: `Bearer Token (JWT)`  
**数据库脚本**: `MySQL/init_database_complete.sql` (完整初始化脚本，包含BCrypt加密密码)

## 🔑 测试账号（密码已用BCrypt加密）

| 工号 | 明文密码 | 角色 | 说明 |
|------|---------|------|------|
| superadmin | admin123456 | ADMIN | 超级管理员 |
| admin | admin123456 | ADMIN | 普通管理员 |
| E001 | employee123456 | EMPLOYEE | 测试员工 |

> 注，为了帮助设计密码校验，员工初始密码改为employee123456，管理员和超管则为admin123456，如果文档里有不符合密码校验的密码，以新密码为准

## ⚠️ 测试前必读

1. **数据库初始化**:
   ```bash
   # 使用完整初始化脚本（包含BCrypt密码）
   mysql -u root -p < MySQL/init_database_complete.sql
   ```

2. **启动Redis**:
   ```bash
   # Windows
   redis-server.exe
   
   # 或如果已安装为服务
   net start Redis
   ```

3. **启动后端服务**:
   ```bash
   cd springboot
   mvn spring-boot:run
   ```

4. **Postman配置JWT Token**:
   - 登录后复制返回的 `token`
   - 在需要认证的接口中添加Header:
     - Key: `Authorization`
     - Value: `Bearer 你的token`
   - 或使用Postman的 `Authorization` 选项卡，选择 `Bearer Token`

## JWT Token认证配置

### ❌ **不需要Token的接口**

这些接口是**公开接口**，在Postman中**不需要**配置Authorization:

| 接口路径 | 说明 | 原因 |
|---------|------|------|
| `POST /api/auth/login` | 登录接口 | 用户还没有Token |
| `POST /api/auth/register` | 员工注册 | 新用户注册 |
| `POST /api/auth/send-code` | 发送验证码 | 忘记密码流程的第一步 |
| `POST /api/auth/reset-password` | 重置密码 | 用邮箱验证码重置 |

### 🔄 Token续期说明

- **有效期**: 24小时
- **自动续期**: 每次请求成功时，Redis中的过期时间会自动延长24小时
- **过期处理**: Token过期后需要重新登录获取新token

### ❌ Token失效的情况

1. **24小时未使用** - Redis中的token自动过期
2. **主动退出登录** - 调用 `/api/auth/logout` 清除Redis中的token
3. **服务器重启** - Redis数据丢失（如未持久化）

## 📐 测试规范与流程

> 本章说明整个测试项目的标准流程与 Postman 配置规范，**AI 负责步骤 1-3，测试人员负责步骤 4**。

### 🤖 AI 负责阶段

#### 步骤 1：接口清理与文档整理

**目标**：保证文档是准确、可执行的测试依据，消除歧义。

- 检查各模块接口是否存在**功能完全重叠**的情况，删除冗余接口
- 检查接口排列顺序是否合理，遵循以下标准顺序排列，减少测试数据依赖风险：

  | 顺序 | 端点类型 | 示例路径 |
  |------|---------|---------|
  | 1 | 新增 | `POST /add` |
  | 2 | 全量查询 | `GET /list` |
  | 3 | 分页查询 | `GET /page` |
  | 4 | 单记录详情 | `GET /{id}` |
  | 5 | 修改 | `PUT /{id}` |
  | 6 | 删除 | `DELETE /batch` |
  | 7 | 统计（如有） | `GET /stats` 或 `/dashboard/summary` |
- 确认每个接口的以下信息完整且准确：
  - 请求方法（GET/POST/PUT/DELETE）
  - 请求路径（含路径参数说明）
  - 权限要求（无需Token / ALL / ADMIN / SUPER_ADMIN）
  - Content-Type（GET无需、POST/PUT须标明）

#### 步骤 2：安全与设计审查（同步修改代码）

**目标**：发现接口设计缺陷并修复，文档、代码、数据库三者同步更新。

##### 🔒 A. 安全审查 — JWT 越权检查

逐一检查每个接口是否存在通过传入他人 ID 来越权操作他人数据的风险：

| 风险模式 | 示例 | 修复方案 |
|---------|------|----------|
| 通过 Params 传入 `userId` 查询他人数据 | `/unread-count?userId=2` | 改为从 JWT Token 自动提取 userId |
| 通过 Body 传入 `userId` 操作他人数据 | `{"userId": 2}` | 改为从 JWT Token 自动提取，不接受客户端传参 |
| 通过 Path Variable 直接操作他人资源 | `DELETE /user/2/profile` | 后端校验资源归属，非管理员只能操作自身 |
| `senderId`/`senderName` 等身份字段由客户端传入 | `{"senderId": 1}` | 后端强制从 JWT 覆盖，忽略客户端传值 |

---

##### 📐 B. 接口设计规范 — 按接口类型

> 以下规范是主流 Spring Boot 项目的标准做法，审查时逐条对照，发现不符之处**同步修改代码**。

---

###### B.1 新增接口（POST / Create）

**HTTP 方法与路径**

- 使用 `POST`，路径为资源复数名词，如 `POST /api/employee/add` 或 `POST /api/employees`
- 不在路径中体现动词（`/createEmployee` 是反模式）

**输入校验（两层，缺一不可）**

第一层：**格式校验**（Controller 层，Bean Validation 注解）

```java
public class CourseCreateDTO {
    @NotBlank(message = "课程名称不能为空")
    @Size(max = 100, message = "课程名称不超过100个字符")
    private String name;

    @NotBlank(message = "课程编号不能为空")
    private String no;

    @NotNull(message = "开始日期不能为空")
    private LocalDate startDate;

    @NotNull(message = "结束日期不能为空")
    private LocalDate endDate;

    @NotNull(message = "容量不能为空")
    @Min(value = 1, message = "容量至少为1")
    @Max(value = 9999, message = "容量不能超过9999")
    private Integer capacity;
}

// Controller 方法加 @Valid 触发校验
@PostMapping("/add")
public Result<?> add(@RequestBody @Valid CourseCreateDTO dto) { ... }
```

常用注解速查：

| 注解 | 用途 | 示例 |
|------|------|------|
| `@NotNull` | 不能为 null（允许空字符串） | 数值、日期、枚举 |
| `@NotBlank` | 不能为空或全空格（String专用） | 名称、工号、描述 |
| `@Size(min,max)` | 字符串长度或集合大小范围 | `@Size(min=6,max=20)` |
| `@Min/@Max` | 数值最小/最大值 | 容量、页码 |
| `@Email` | 邮箱格式 | email字段 |
| `@Pattern(regexp)` | 正则校验 | 手机号、工号格式 |
| `@Past/@Future` | 日期必须是过去/未来 | 出生日期、到期日 |

第二层：**业务规则校验**（Service 层，手写逻辑）

```java
public void addCourse(CourseCreateDTO dto) {
    // 1. 业务唯一性检查
    if (courseMapper.existsByNo(dto.getNo())) {
        throw new BusinessException("课程编号已存在");
    }
    // 2. 跨字段业务规则
    if (dto.getStartDate().isAfter(dto.getEndDate())) {
        throw new BusinessException("开始日期不能晚于结束日期");
    }
    // 3. 关联数据存在性检查（如归属分类必须存在）
    // ...
    courseMapper.insert(entity);
}
```

**返回值规范**

- 成功：`data` 字段推荐返回新记录的 **id**（方便前端跳转详情、后续操作，无需再查一次）
- 若业务上不需要 id（如发送验证码），则 `data: null`，并在文档中注明

```json
{ "code": 200, "msg": "添加成功", "data": { "id": 15 } }
```

**审查清单**

- [ ] Controller 方法参数是否加了 `@Valid` / `@Validated`
- [ ] 所有必填字段是否有对应的 `@NotNull` / `@NotBlank`
- [ ] 字符串长度是否有 `@Size` 上限（防止超长字符串写入数据库）
- [ ] 数值字段是否有合理的 `@Min` / `@Max`
- [ ] Service 层是否做了唯一性和跨字段业务规则校验
- [ ] 是否有全局异常处理器捕获 `BindException` 并返回统一格式

---

###### B.2 修改接口（PUT / Update）

**全量 PUT vs 部分 PATCH**

- **PUT（全量替换，推荐）**：客户端传完整对象，后端整条覆盖。实现简单，适合本项目
- **PATCH（部分更新）**：只传需要修改的字段，未传字段保持不变。实现复杂（需逐字段判空），小项目慎用

**标准执行步骤（Service 层）**

```java
public void updateCourse(Integer id, CourseUpdateDTO dto) {
    // 1. 先查，确认记录存在
    Course existing = courseMapper.selectById(id);
    if (existing == null) {
        throw new BusinessException("课程不存在");
    }
    // 2. 状态机校验（INACTIVE 的课程能否被重新激活？）
    if ("INACTIVE".equals(existing.getStatus()) && !"INACTIVE".equals(dto.getStatus())) {
        throw new BusinessException("已停用的课程不允许修改");
    }
    // 3. 关联约束校验（已有人报名，不能缩减容量低于当前已报名数）
    if (dto.getCapacity() < existing.getEnrolled()) {
        throw new BusinessException("容量不能小于当前已报名人数（" + existing.getEnrolled() + "）");
    }
    // 4. 执行更新
    courseMapper.updateById(dto);
}
```

**不可修改字段处理**

以下字段后端应强制忽略客户端传值（即使客户端传了，也不写入数据库）：

| 字段类型 | 示例 | 处理方式 |
|---------|------|----------|
| 主键 | `id` | 从 Path Variable 获取，Body 中忽略 |
| 业务唯一标识 | `username`, `no`（课程编号） | 设为不可修改，审查期间明确标注 |
| 创建时间 | `createTime` | 后端控制，不接受客户端传值 |
| 创建人 | `createBy` | 后端控制，不接受客户端传值 |
| 更新时间 | `updateTime` | 后端自动填充 `NOW()` |

**返回值规范**

- 成功：`data: null`，`msg: "修改成功"`
- 记录不存在：返回业务错误，明确提示

**审查清单**

- [ ] 是否在 Service 层先查再改（而不是直接 update，避免 0 行受影响时静默失败）
- [ ] 是否有状态机校验（如 INACTIVE 状态的课程不允许被修改）
- [ ] `createTime` / `createBy` 等字段是否被 DTO 排除在外（MyBatis-Plus 用 `@TableField(fill = FieldFill.INSERT)` 控制）
- [ ] 是否有关联约束校验（如缩减容量不能低于已报名人数）
- [ ] 跨字段规则是否在 Service 层重新校验（不能仅依赖前端）

---

###### B.3 分页查询接口（GET / Page）

**标准请求参数设计**

```
GET /api/course/page?pageNum=1&pageSize=10&sortBy=createTime&sortOrder=desc&status=ACTIVE&keyword=Java
```

| 参数 | 类型 | 默认值 | 验证规则 | 说明 |
|------|------|--------|----------|------|
| `pageNum` | Integer | 1 | `>= 1` | 页码 |
| `pageSize` | Integer | 10 | `1 ~ 200` | 每页条数，超出上限返回错误 |
| `sortBy` | String | createTime | 白名单校验（可选增强） | 排序字段，非所有接口都需要；若实现则必须做白名单过滤 |
| `sortOrder` | String | desc | `asc` / `desc`（可选增强） | 排序方向，与 `sortBy` 配对；不支持排序的接口删除此参数 |
| 业务筛选参数 | — | — | 按字段类型 | `status`, `keyword`, `startDate` 等 |

**排序白名单（必须实现，防 SQL 注入）**

`ORDER BY` 子句的字段名不能用 PreparedStatement 预编译占位符，必须手动过滤：

```java
private static final Set<String> ALLOWED_SORT_FIELDS =
    Set.of("createTime", "startDate", "name", "enrolled", "capacity");

if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
    sortBy = "createTime"; // 回落到安全默认值，不报错
}
String orderClause = sortBy + " " + ("asc".equalsIgnoreCase(sortOrder) ? "ASC" : "DESC");
```

**全量模式标准设计**

> **主流做法：分页端点与全量端点职责分离，使用独立的 `/list` 端点；分页端点只做分页，不兼顾全量。**

两个端点的职责和语义截然不同，不应让一个端点承担两种行为：

| 端点 | 路径示例 | 适用场景 | 返回结构 |
|------|---------|---------|----------|
| **分页查询** | `GET /api/course/page?pageNum=1&pageSize=10` | 列表页面，有翻页组件 | `PageInfo<T>`（含 total/pages 等分页元信息） |
| **全量查询** | `GET /api/course/list` | 下拉框选项、导出、前端本地聚合 | `List<T>`（普通数组，无分页包装） |

`/list` 端点支持所有业务筛选参数（`status`、`keyword` 等），但**不接受** `pageNum`/`pageSize`/`sortBy`，`data` 直接是数组：

```json
{ "code": 200, "msg": "操作成功", "data": [ {...}, {...} ] }
```

**不推荐的做法（禁止使用）**

| 方案 | 原因 |
|------|------|
| 分页接口加 `all=true` 参数触发全量 | 一个端点两种行为，返回结构含义模糊，前后端都难以维护 |
| `pageSize=-1` 触发全量 | 语义不直观，PageHelper 对 -1 处理方式不一致 |
| 省略 `pageNum/pageSize` = 全量 | 调用方漏传参数会意外触发全表扫描，危险 |

**标准返回结构**

分页端点始终返回 PageInfo 对象：

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "total": 42,
    "list": [ ... ],
    "pageNum": 1,
    "pageSize": 10,
    "pages": 5,
    "isFirstPage": true,
    "isLastPage": false
  }
}
```

**参数校验规范**

```java
// 分页端点 - 只做分页，参数有明确默认值和合理上限
@GetMapping("/page")
public Result<PageInfo<Course>> page(
    @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
    @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
    @RequestParam(required = false) String status
    // 其他业务筛选参数...
) {
    return Result.success(courseService.page(pageNum, pageSize, status));
}

// 全量端点 - 独立端点，不接受分页参数
@GetMapping("/list")
public Result<List<Course>> list(
    @RequestParam(required = false) String status
    // 其他业务筛选参数...
) {
    return Result.success(courseService.listByCondition(status));
}
```

**审查清单**

- [ ] 是否有 `pageNum >= 1` 的校验（pageNum=0 会导致 PageHelper 行为异常）
- [ ] 是否有 `pageSize` 上限校验（建议上限 200，防止全表扫描）
- [ ] 排序字段是否做了白名单校验（防 SQL 注入）
- [ ] 全量模式是否使用独立 `/list` 端点，分页端点是否移除了 `all`/`pageSize=-1` 逻辑
- [ ] 筛选条件是否足够（是否有前端需要但后端未实现的常见过滤条件）
- [ ] 模糊查询是否避免了前缀 `%` 导致索引失效（`LIKE '李%'` 可走索引，`LIKE '%李%'` 不行）

---

###### B.4 删除接口（DELETE）

**软删除 vs 硬删除**

| 方式 | 做法 | 适用场景 |
|------|------|---------|
| **软删除（推荐）** | 加 `deleted` 字段标记，不物理删除 | 有审计需求、数据需保留历史、关联数据多 |
| **硬删除** | 物理删除，配合 ON DELETE CASCADE | 子数据无独立意义（如用户的 session 记录） |

本项目当前使用**硬删除**，审查时需确保每个删除接口都做了级联检查。

**级联检查标准流程**

```java
public void deleteCourse(Integer id) {
    // 1. 确认记录存在
    Course course = courseMapper.selectById(id);
    if (course == null) {
        throw new BusinessException("课程不存在");
    }
    // 2. 检查强关联（有此数据则禁止删除）
    int activeCount = employeeCourseMapper.countByStatusIn(
        id, List.of("ENROLLED", "COMPLETED")
    );
    if (activeCount > 0) {
        throw new BusinessException(
            "该课程下有 " + activeCount + " 名学员（报名中或已完成），无法删除"
        );
    }
    // 3. 可以级联删除的弱关联（如 DROPPED 状态记录）
    employeeCourseMapper.deleteDroppedByCourseId(id);
    // 4. 删除主记录
    courseMapper.deleteById(id);
}
```

**三种策略对照**

| 策略 | 触发条件 | 实现 | 本项目适用情况 |
|------|---------|------|---------------|
| **禁止删除** | 有 ENROLLED/COMPLETED 关联 | 查关联数 > 0 → 报错 | 删课程、删员工（有报名记录时） |
| **级联硬删除** | 关联数据无独立意义 | 先删子表再删主表（事务内） | 删 DROPPED 状态的报名记录 |
| **软删除** | 数据需保留但不显示 | 标 `deleted=1` | 若引入软删除，优先用于课程和员工 |

**接口数量设计原则：合并还是拆分？**

> **核心原则不是"越少越好"，而是"每个接口职责单一、语义清晰"。** 接口过多固然冗余，但强行合并不同语义的接口同样有害——会让调用方困惑，且一个参数的变化可能触发完全不同的逻辑。

删除接口是**适合合并**的典型场景：**单条删除是批量删除 `ids=[1]` 的特例**，没有理由同时维护两个接口。主流做法是**只保留批量删除入口，以数组入参统一覆盖单条和多条**：

```
// 只需这一个端点，同时覆盖单条和多条
DELETE /api/course/batch
Body: { "ids": [5] }          // 删单条
Body: { "ids": [1, 2, 3] }   // 批量删
```

```java
@DeleteMapping("/batch")
@Transactional
public Result<?> batchDelete(@RequestBody @Valid BatchDeleteDTO dto) {
    courseService.batchDelete(dto.getIds());
    return Result.success(null);
}

public class BatchDeleteDTO {
    @NotEmpty(message = "ids不能为空")
    @Size(max = 100, message = "单次最多删除100条")
    private List<Integer> ids;
}
```

Service 层对每条 id 都执行级联校验，任何一条有强关联则整体回滚（`@Transactional` 保证原子性）：

```java
@Transactional
public void batchDelete(List<Integer> ids) {
    for (Integer id : ids) {
        // 逐条检查级联约束，有问题直接抛异常触发回滚
        deleteSingle(id);
    }
}
```

**合并 vs 拆分的判断标准**

| 情况 | 做法 | 示例 |
|------|------|------|
| 操作语义完全相同，只是数量不同 | **合并**，用数组统一入参 | 单条删除 + 批量删除 |
| 操作语义不同，只是路径相似 | **拆分**，各自独立 | 登录 vs 注册；查自己 vs 查他人 |
| 参数差异很大，合并导致大量可空字段 | **拆分**，否则文档无法表达清楚 | 发送全员通知 vs 发送个人通知 |

**幂等性要求**

DELETE 方法按 HTTP 语义应是**幂等的**：对同一资源重复调用应返回成功（而非"记录不存在"的错误）。但在关联校验场景下，若第一次删除成功、第二次"记录不存在"时，返回业务错误是可接受的。文档中需明确标注该接口的幂等性行为。

**审查清单**

- [ ] 是否将单条删除和批量删除合并为统一的 `/batch` 端点（`ids` 数组入参）
- [ ] 是否对 `ids` 的长度设置上限（防止单次删除过多导致锁表，建议 `@Size(max=100)`）
- [ ] 删除前是否查询了所有强关联表（ENROLLED/COMPLETED 状态记录）
- [ ] 错误消息是否告知了关联数量（"有 N 名学员报名中，无法删除"比"无法删除"更有用）
- [ ] 批量级联删除是否在 `@Transactional` 事务内执行（任意一条失败则全部回滚）
- [ ] 超级管理员自己能否被删除（应在 Service 层禁止）

---

###### B.5 统计与计数接口（GET / Count / Stats）

统计接口是独立的接口类型，不属于分页查询，也不属于详情查询。常见于仪表板卡片、图表数据、徽标计数。

**核心设计原则：按"消费场景"聚合，而非按"字段"拆分**

> 一个常见的错误做法是为每个统计字段单独建一个接口：`/count-active`、`/count-by-status`、`/count-by-department`……这会导致前端加载仪表盘时发出大量并发请求，而每次请求后端都要独立查一次数据库。
>
> 正确做法是：**把同一个页面或组件所需的所有统计数据，合并到一个接口里一次返回**。

**两种合理的统计端点**

| 类型 | 路径示例 | 适用场景 | 返回结构 |
|------|---------|---------|----------|
| **聚合摘要**（最常用） | `GET /api/dashboard/summary` | 仪表盘、概览卡片，一次性返回多项统计 | `data: { key: value, ... }` |
| **高频单值计数** | `GET /api/notification/unread-count` | 需要实时轮询、或独立展示的单个数字（如消息徽标） | `data: 5` |

**聚合摘要接口示例（推荐）**

仪表盘页面所有卡片数据一次返回，后端用几条 COUNT 查询拼装，前端一次请求搞定：

```json
// GET /api/dashboard/summary
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "totalEmployee": 50,
    "activeEmployee": 48,
    "totalCourse": 10,
    "activeCourse": 4,
    "totalEnrollment": 120,
    "completionRate": 0.65,
    "enrollmentByDept": [
      { "label": "客户服务部", "count": 32 },
      { "label": "技术部",     "count": 28 }
    ]
  }
}
```

图表数据（分组统计）也整合在摘要里，不单独拆出 `/stats/by-department` 这样的接口。

**单值计数接口何时独立**

满足以下条件时，单独建一个计数接口才合理：

1. **高频轮询**：如未读通知数，前端每 30 秒刷新一次，不应每次都拉整个仪表盘摘要
2. **跨页面复用**：多个页面的 Header 都要显示这个数字，与仪表盘无关
3. **数据归属隔离**：用户只能查自己的（如"我的未读数"），而摘要接口是管理员全局视角

**为什么不设计通用统计接口（如 `/stats?groupBy=department&entity=employee`）**

这是过度设计的陷阱，实际项目中几乎没有这样做的：

- 参数组合爆炸，无法对每种组合做针对性的索引优化
- 前端难以做类型推断，返回结构不固定（TS 类型无法静态声明）
- 安全审计困难（哪些字段可以被统计？哪些字段包含敏感信息？）
- 实际上每个统计场景的 SQL 都有细微差异，抽象层反而是负担

正确方式是：**为每个真实的业务场景写一个具名的统计端点**，命名清晰，SQL 针对性优化。

**权限设计**

- 用户自己的统计数据（如"我的未读通知数"）：`ALL` 权限，从 JWT 自动提取 userId，**不接受 `userId` 参数**
- 系统级汇总统计（如仪表盘摘要）：`ADMIN` 权限

**审查清单**

- [ ] 同一页面所需的多项统计是否合并到一个接口（避免仪表盘发出 5+ 个统计请求）
- [ ] 是否从 JWT 中提取用户身份（防止通过传 `userId=2` 查他人数据）
- [ ] 计算量较大的摘要统计是否加了缓存（Redis `SETEX` 或 Spring `@Cacheable`，通常 5~60 秒 TTL）
- [ ] 高频轮询的单值计数是否有索引支持（如 `notification` 表 `target_id + is_read` 联合索引）
- [ ] 百分比字段是否统一了精度（建议 `double` 保留 2 位小数，如 `0.65` 表示 65%，文档中注明）

---

###### B.6 单记录详情查询接口（GET / Detail）

根据 ID 查询单条记录，是最基础的查询模式，用于"查看详情"和"编辑前回填"两个场景。

**路径规范**

```
GET /api/course/{id}
GET /api/employee/{id}
```

Path Variable 是**唯一**的输入，不允许通过 Query String 再传 id。

**标准执行步骤（Service 层）**

```java
public Course getById(Integer id) {
    Course course = courseMapper.selectById(id);
    if (course == null) {
        throw new BusinessException("课程不存在");
    }
    return course;
}
```

**返回值规范**

- 成功：`data` 为完整实体对象，**不返回**密码、内部控制字段等敏感信息
- 记录不存在：返回业务错误（本项目约定 `code: 500`，`msg: "xxx不存在"`）

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "id": 4,
    "name": "合规风控基础培训",
    "no": "C004",
    "status": "ACTIVE",
    "startDate": "2026-03-10",
    "endDate": "2026-04-20",
    "capacity": 30,
    "enrolled": 2
  }
}
```

**与列表查询的字段差异**

详情接口可以返回比列表更多的字段（列表通常裁剪字段以减小响应体），但不能返回更少。常见的差异：

| 字段类型 | 列表 (`/page`) | 详情 (`/{id}`) |
|---------|--------------|--------------|
| 基础字段 | ✅ | ✅ |
| 长文本（描述、备注） | ❌ 通常省略 | ✅ 完整返回 |
| 关联数据（如 employeeName） | 视情况 JOIN | ✅ 完整 JOIN |
| 敏感字段（password） | ❌ | ❌ |

**权限设计**

- 管理员查他人数据：ADMIN 权限，Path Variable 是目标记录的 id，合法
- 员工查自己数据：应使用 `GET /api/auth/me` 等从 JWT 提取 id 的接口，而非 `GET /api/employee/{id}`（后者是管理员接口）

**审查清单**

- [ ] 路径参数 `id` 是否有非法类型保护（传 `abc` 时应返回"参数类型错误"而非 500）
- [ ] 记录不存在时是否返回明确的业务错误（而非返回 `data: null` 让前端自己判断）
- [ ] 返回对象是否排除了密码等敏感字段（通过 DTO 或 `@JsonIgnore`）
- [ ] 是否存在员工可以通过此接口查询他人信息的越权风险（EMPLOYEE 角色应被 403 拦截）

跨模块字段命名必须保持一致，以下为本项目约定：

| 字段用途 | 统一字段名 | 类型 | 说明 |
|---------|-----------|------|------|
| 主键 | `id` | Integer | 所有表统一用 `id` |
| 创建时间 | `createTime` | LocalDateTime | Java 端驼峰，数据库端 `create_time` |
| 更新时间 | `updateTime` | LocalDateTime | 同上 |
| 记录状态 | `status` | String | 枚举值大写：`ACTIVE`/`INACTIVE` |
| 软删除标志 | `deleted` | Integer | `0=正常` / `1=已删除` |
| 页码 | `pageNum` | Integer | 统一用 `pageNum`，不用 `page`/`currentPage` |
| 每页条数 | `pageSize` | Integer | 统一用 `pageSize`，不用 `size`/`limit` |
| 操作人 ID | `operatorId` | Integer | 从 JWT 提取，不接受客户端传值 |
| 布尔类型 | `isSuper`(int) / `all`(boolean) | — | 数据库用 `tinyint(1)`，JSON 中尽量用 boolean |

---

##### 🔄 D. 全局异常处理规范

所有接口共用的错误处理机制，审查时确认以下都已实现：

| 异常类型 | 触发场景 | HTTP 状态码 | 返回格式 |
|---------|---------|------------|---------|
| `MethodArgumentNotValidException` | `@Valid` 校验失败 | 200（本项目约定） | `{"code":400,"msg":"课程名称不能为空","data":null}` |
| `BusinessException` | 业务规则不满足 | 200 | `{"code":500,"msg":"具体业务原因","data":null}` |
| `AccessDeniedException` | 权限不足 | 403 | Spring Security 默认处理 |
| `ConstraintViolationException` | `@Validated` + 方法参数校验失败 | 200 | 同 `MethodArgumentNotValidException` |
| 未捕获异常 | 系统异常 | 200 | `{"code":500,"msg":"服务器内部错误","data":null}`（不暴露堆栈） |

> ⚠️ **安全要求**：生产环境全局异常处理器捕获未知异常时，只返回通用错误信息（"服务器内部错误"），**绝不**将异常堆栈、SQL 语句、类名等内部信息暴露给客户端。

---

#### 步骤 3：数据准备、用例设计与接口文档完善

**目标**：确保数据库初始化数据能覆盖所有测试用例，设计相互独立的用例，并补充前端集成说明与接口改进建议。

**数据库准备原则**

- 每条测试数据需标注其支撑的测试用例编号（注释形式写在 SQL 中）
- 数量原则：分页测试至少准备超过 `pageSize` 条数据；`limit` 截断测试需准备超过 `limit` 条数据
- 涵盖所有枚举值（如状态、类型字段的所有合法值各有至少一条数据）
- **所有种子数据必须使用固定、可预测的 ID**（在 SQL 中显式指定，如 `INSERT INTO notification (id, ...) VALUES (100, ...)`），禁止依赖自增随机 ID，确保每个测试用例可以直接硬编码引用

**用例设计原则**

每个接口至少覆盖以下类型的用例：

| 用例类型 | 说明 |
|---------|------|
| 正常流程（Happy Path） | 传入合法参数，验证返回200和正确数据 |
| 边界值 | 空列表、pageNum超范围、limit=1/limit超出总数 |
| 必填参数缺失 | 缺少必填字段，验证返回错误信息 |
| 非法枚举值 | 传入不在允许范围内的枚举值 |
| 权限校验 | 用 employeeToken 访问 ADMIN 接口应返回 403；用 adminToken 访问 ALL 接口应返回 200 |
| JWT 越权防护 | 针对已修复的越权问题，验证修复生效（不同 token 结果隔离） |
| 幂等性 | 重复调用同一操作（重复标记已读、重复删除）的行为符合预期 |

**📌 用例编号规范（TC 编号规则）**

用例编号格式：`TC-{模块章节号}.{接口序号}-{三位序号}`，例如 `TC-6.1-001`。

**接口内部编号顺序**遵循如下四段划分，序号跨段可以非连续（便于插入新用例）：

| 编号段 | 用例类型 | 典型场景 |
|--------|----------|----------|
| 001 – 099 | **正常路径（Happy Path）** | 合法参数的各种变体：不同枚举值、不同角色、组合筛选 |
| 100 – 199 | **边界值** | 最小必填项、空数组、limit=1、pageNum超范围、幂等性验证 |
| 200 – 299 | **异常/错误路径** | 缺少必填字段、非法枚举值、ID不存在、重复操作失败 |
| 900 – 999 | **权限与安全** | 403越权访问、JWT越权防护、不同Token结果隔离 |

> ⚠️ **编号稳定性原则**：TC 编号一旦创建不随排期变动，新增用例在对应段尾追加；测试报告、Bug 单中的编号保持永久可追溯。

**✅ 测试独立性设计**

> **核心原则**：每个用例必须能够在 Collection 中任意位置单独执行，不依赖其他用例是否先执行。

**实现方式（优先级由高到低）**：

1. **优先依赖初始化数据（首选）**：所有查询、修改、删除类用例所需的目标数据，均使用 `init_database_complete.sql` 中预置的固定 ID 数据，不依赖其他测试产生的数据
2. **文件夹内顺序依赖（次选）**：若某用例确实需要动态数据（如 POST 新增后立刻 GET 验证），则将这两个用例放在**同一个接口文件夹**内，并在文档中明确标注依赖关系与顺序；在 POST 用例的 Tests 脚本中将返回的 id 存入环境变量供后续用例使用
3. **禁止跨文件夹顺序依赖**：严禁设计"必须先执行文件夹 A 再执行文件夹 B"的依赖关系

---

**📋 接口文档完善（前端集成说明与改进建议）**

> AI 须在每个接口的**业务规则**板块之后，追加以下两个标准板块。这两个板块面向前端开发者和未来迭代，与测试执行无关，但属于接口文档的必要组成部分。

**板块模板（每个接口都必须输出）**：

````markdown
**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | （何时触发此接口，如：页面加载时 / 用户点击提交按钮 / 路由切换时） |
| **请求构造** | （关键参数从哪里获取，如：从 Pinia Store / 路由参数 / 表单输入 / 本地存储） |
| **响应处理** | （成功时如何更新 UI；失败时如何给用户反馈，如：ElMessage.error / 跳转登录页） |
| **注意事项** | （如：需要携带 Authorization header / 防重复提交 / 文件上传特殊处理 / 枚举值前端显示映射） |

**接口备注与改进建议**

- **已知限制**：（当前实现的约束，如：不支持模糊搜索、无法批量操作、返回字段不含某数据等）
- **潜在改进**：（未来可考虑的优化，如：增加缓存、添加筛选条件、引入乐观锁等）
- **前后端约定**：（双方必须对齐的事项，如：时间字段格式、枚举值含义映射、分页参数默认值等）
````

> 💡 **填写建议**："已知限制"和"潜在改进"不必面面俱到，写真正影响使用的点即可；"前端集成说明"中的"调用时机"和"响应处理"是前端开发者最常查阅的部分，务必具体（避免写"成功时提示用户"这类无实质信息的内容）。

---

### 👤 测试人员手动阶段

#### 步骤 4：Postman 实现与执行

> **原则**：此阶段只负责按文档实现并验证，不做设计判断。设计问题应在步骤 1-2 中已完全解决。

**4.1 环境变量配置（首次使用必做）**

在 Postman 中创建名为 `bank-training-dev` 的 Environment，配置以下变量：

| 变量名 | 初始值 | 说明 |
|--------|--------|------|
| `baseUrl` | `http://localhost:8888` | 后端服务地址 |
| `superAdminToken` | *(登录后自动填充)* | 超级管理员 JWT Token |
| `adminToken` | *(登录后自动填充)* | 普通管理员 JWT Token |
| `employeeToken` | *(登录后自动填充)* | 员工 JWT Token |

> ⚠️ **默认测试账号说明**：本文档所有测试用例中引用的 `employeeToken`、`adminToken`、`superAdminToken` 均默认对应以下三个固定账号。若你在 Postman 中手动登录获取 Token，请务必使用这三个账号，否则通知所有权（targetId）等涉及 userId 的用例将无法正确命中预置种子数据。

**📌 三个默认测试账号**

| 环境变量 | 登录账号 | 角色 | 数据库主键 | 说明 |
|---------|---------|------|-----------|------|
| `employeeToken` | E001 / employee123456 | EMPLOYEE | employee.id = 1（李明） | 所有 PERSONAL 通知 targetId=1 均属于此账号 |
| `adminToken` | admin / admin | ADMIN | admin.id = 2（系统管理员） | 普通管理员，无超级权限 |
| `superAdminToken` | superadmin / admin | ADMIN | admin.id = 1（超级管理员） | 超级管理员，is_super=1 |

**对应登录请求 Body（`POST /api/auth/login`）**

```json
// 测试用例1：管理员登录 → 获取 adminToken
{
  "username": "admin",
  "password": "admin",
  "role": "ADMIN"
}
```

```json
// 测试用例2：员工登录 → 获取 employeeToken
{
  "username": "E001",
  "password": "employee123456",
  "role": "EMPLOYEE"
}
```

```json
// 测试用例3：超级管理员登录 → 获取 superAdminToken
{
  "username": "superadmin",
  "password": "admin",
  "role": "ADMIN"
}
```

**每个用例请求需配置以下内容：**

| 配置项 | 说明 |
|--------|------|
| **请求名称** | 使用用例编号 + 场景名，如 `TC-6.1-001 发送全员系统通知` |
| **URL** | 使用 `{{baseUrl}}` 变量，路径参数填实际测试值 |
| **Method** | 严格按文档（GET/POST/PUT/DELETE） |
| **Params** | GET 请求的 Query String，按文档该用例的参数填写 |
| **Body** | POST/PUT 请求选 `raw → JSON`，粘贴文档中该用例的 Body |
| **Authorization** | 优先设为 `Inherit auth from parent`（继承文件夹默认）；仅该用例 Token 与文件夹不同时才单独覆盖 |
| **Tests Script** | 写断言验证该用例的**预期结果**，至少验证状态码，重要用例验证返回字段值 |

**文件夹默认 Authorization 配置规则**

点击文件夹 → Authorization 选项卡 → Type 选 `Bearer Token`，按以下规则设置默认 Token：

| 图标 | 含义 | 文件夹默认 Token |
|------|------|----------------|
| 🔐 | ADMIN 专属接口（employee 访问应 403） | `{{adminToken}}` |
| 📖 + 主要业务是**员工操作** | ALL 权限但以员工视角为主（查自己通知、标记已读等） | `{{employeeToken}}` |
| 📖 + 主要业务是**管理员操作** | ALL 权限但以管理员视角为主（查通知详情、删除通知等） | `{{adminToken}}` |

**Tests 脚本最小模板：**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

## 一、登录认证模块 (LoginController)

**Controller文件**: `com.example.controller.LoginController`  
**模块说明**: 处理用户登录、短信验证码发送和密码重置等认证相关功能

---

### 1.1 用户登录 🔓

**功能描述**: 管理员和员工通过工号密码登录系统，返回 JWT Token 和用户信息

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/auth/login`
- **Content-Type**: `application/json`
- **权限**: 🔓 无需认证

**请求Body参数 (JSON)**

| 参数名   | 类型   | 是否必填 | 说明                                   |
| -------- | ------ | -------- | -------------------------------------- |
| username | String | **是**   | 用户工号                               |
| password | String | **是**   | 登录密码                               |
| role     | String | **是**   | 用户角色，只能是 `ADMIN` 或 `EMPLOYEE` |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "登录成功",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
    "user": {
      "id": 2,
      "username": "admin",
      "name": "系统管理员",
      "role": "ADMIN",
      "email": "admin@bank.com",
      "phone": "13800138000",
      "status": "ACTIVE",
      "isSuper": 0
    }
  }
}
```

**Tests 脚本**

```javascript
// 正向测试（管理员/员工登录成功时使用；同时自动保存 Token）
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
if (res.code === 200 && res.data && res.data.token) {
    var role = res.data.user.role;
    if (role === "ADMIN" || role === "SUPER_ADMIN") {
        pm.environment.set("adminToken", res.data.token);
    } else if (role === "EMPLOYEE") {
        pm.environment.set("employeeToken", res.data.token);
    }
    pm.environment.set("authToken", res.data.token);
}
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

**测试用例表**

| 用例编号   | 测试场景        | 请求Body                                                     | 预期结果                        |
| ---------- | --------------- | ------------------------------------------------------------ | ------------------------------- |
| TC-1.1-001 | 管理员登录-成功 | `{"username":"admin","password":"admin","role":"ADMIN"}`     | 200，返回管理员信息             |
| TC-1.1-002 | 超级管理员登录  | `{"username":"superadmin","password":"admin","role":"ADMIN"}` | 200，is_super=1                 |
| TC-1.1-003 | 员工登录-成功   | `{"username":"E001","password":"employee123456","role":"EMPLOYEE"}` | 200，返回员工信息               |
| TC-1.1-004 | 密码错误        | `{"username":"admin","password":"wrongpass","role":"ADMIN"}` | 错误，提示密码错误              |
| TC-1.1-005 | 工号不存在      | `{"username":"notexist","password":"employee123456","role":"EMPLOYEE"}` | 错误，提示工号不存在            |
| TC-1.1-006 | 角色错误        | `{"username":"admin","password":"admin","role":"INVALID"}`   | 错误，角色只能是ADMIN或EMPLOYEE |
| TC-1.1-007 | 工号为空        | `{"username":"","password":"admin","role":"ADMIN"}`          | 错误，工号不能为空              |
| TC-1.1-008 | 密码为空        | `{"username":"admin","password":"","role":"ADMIN"}`          | 错误，密码不能为空              |
| TC-1.1-009 | 账号被禁用      | `{"username":"E999","password":"employee123456","role":"EMPLOYEE"}` | 错误，账号已被禁用              |

**各测试用例 Body**

```json
// TC-1.1-001 管理员登录
{
  "username": "admin",
  "password": "admin",
  "role": "ADMIN"
}
```

```json
// TC-1.1-002 超级管理员登录
{
  "username": "superadmin",
  "password": "admin",
  "role": "ADMIN"
}
```

```json
// TC-1.1-003 员工登录
{
  "username": "E001",
  "password": "employee123456",
  "role": "EMPLOYEE"
}
```

```json
// TC-1.1-004 密码错误
{
  "username": "admin",
  "password": "wrongpass",
  "role": "ADMIN"
}
```

```json
// TC-1.1-005 工号不存在
{
  "username": "notexist",
  "password": "employee123456",
  "role": "EMPLOYEE"
}
```

```json
// TC-1.1-006 角色错误
{
  "username": "admin",
  "password": "admin",
  "role": "INVALID"
}
```

```json
// TC-1.1-007 工号为空
{
  "username": "",
  "password": "admin",
  "role": "ADMIN"
}
```

```json
// TC-1.1-008 密码为空
{
  "username": "admin",
  "password": "",
  "role": "ADMIN"
}
```

```json
// TC-1.1-009 账号被禁用（需存在 status=INACTIVE 的账号）
{
  "username": "E999",
  "password": "employee123456",
  "role": "EMPLOYEE"
}
```

**业务规则**

1. 密码使用 BCrypt 加密存储和验证
2. 账号状态为 `INACTIVE` 时禁止登录
3. 区分管理员（admin 表）和员工（employee 表）
4. 登录成功返回 JWT Token 和完整用户信息（密码字段除外）
5. Token 存储在 Redis 中，有效期 24 小时，支持自动续期
6. 连续登录失败 5 次后账号锁定 10 分钟

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 登录页面点击"登录"按钮                                       |
| **请求构造** | `POST /api/auth/login`，Body 含 username/password/role       |
| **响应处理** | 成功：保存 `data.token` 至本地存储，跳转对应首页；失败展示 `msg` |
| **注意事项** | 前端可根据 `data.user.role` 区分管理员/员工页面；isSuper=1 时展示超管专属功能 |

**接口备注与改进建议**

- Tests 脚本中已内置 Token 自动保存逻辑，登录成功后 `{{adminToken}}`/`{{employeeToken}}` 自动写入环境变量，无需手动复制
- 登录成功后需同步把 `data.user` 存入 `currentUser` 环境变量，便于后续接口调试

### 1.2 发送短信验证码 

**功能描述**: 根据工号查询绑定的手机号，通过阿里云短信服务发送验证码，用于密码重置。开发环境未配置阿里云密钥时，验证码打印到控制台并存入 Redis

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/auth/send-code`
- **Content-Type**: `application/json`

**请求Body参数 (JSON)**

| 参数名   | 类型   | 是否必填 | 说明                        |
| -------- | ------ | -------- | --------------------------- |
| username | String | **是**   | 用户工号                    |
| role     | String | **是**   | 用户角色：ADMIN 或 EMPLOYEE |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "验证码已发送到手机: 139****9001",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

**测试用例表**

| 用例编号   | 测试场景               | Body                                     | 预期结果                        |
| ---------- | ---------------------- | ---------------------------------------- | ------------------------------- |
| TC-1.2-001 | 管理员发送短信验证码   | `{"username":"admin","role":"ADMIN"}`    | 200，验证码已发送到手机: 138****8000 |
| TC-1.2-002 | 员工发送短信验证码     | `{"username":"E001","role":"EMPLOYEE"}`  | 200，验证码已发送到手机: 139****9001 |
| TC-1.2-003 | 工号不存在             | `{"username":"notexist","role":"ADMIN"}` | 错误，该工号不存在               |
| TC-1.2-004 | 角色错误               | `{"username":"admin","role":"INVALID"}`  | 错误，角色错误                   |
| TC-1.2-005 | 工号为空               | `{"username":"","role":"ADMIN"}`         | 错误，工号不能为空               |
| TC-1.2-006 | 未绑定手机号           | username=未绑定手机号的账号              | 错误，该账号未绑定手机号,请联系管理员 |

**各测试用例 Body**

```json
// TC-1.2-001 管理员获取短信验证码
{
  "username": "admin",
  "role": "ADMIN"
}
```

```json
// TC-1.2-002 员工获取短信验证码
{
  "username": "E001",
  "role": "EMPLOYEE"
}
```

```json
// TC-1.2-003 工号不存在
{
  "username": "notexist",
  "role": "ADMIN"
}
```

```json
// TC-1.2-004 角色错误
{
  "username": "admin",
  "role": "INVALID"
}
```

```json
// TC-1.2-005 工号为空
{
  "username": "",
  "role": "ADMIN"
}
```

**业务规则**

1. 根据 `role` 决定查询 admin 表或 employee 表，获取对应手机号
2. 手机号为空或未绑定时返回错误，提示联系管理员绑定
3. 生产环境：通过阿里云 `SendSmsVerifyCode` API 发送，阿里云自动生成和管理验证码
4. 开发环境（`aliyun.sms.enabled=false`）：验证码打印到控制台并存入 Redis，有效期 5 分钟
5. 响应中手机号做掩码处理（如 `139****9001`），不暴露完整号码

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 忘记密码页面点击"发送验证码"按钮                             |
| **请求构造** | `POST /api/auth/send-code`，Body 含 username 和 role         |
| **响应处理** | 成功：展示 `msg`（含掩码手机号），启动 60 秒倒计时；失败：展示 `msg` |
| **注意事项** | 前端需做 60 秒发送间隔限制，避免频繁请求；开发环境从控制台查看验证码 |

---

### 1.3 重置密码 

**功能描述**: 通过短信验证码重置密码。需先调用 1.2 发送验证码接口获取验证码，再提交验证码和新密码完成重置

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/auth/reset-password`
- **Content-Type**: `application/json`

**请求Body参数 (JSON)**

| 参数名      | 类型   | 是否必填 | 说明                        |
| ----------- | ------ | -------- | --------------------------- |
| username    | String | **是**   | 用户工号                    |
| role        | String | **是**   | 用户角色：ADMIN 或 EMPLOYEE |
| code        | String | **是**   | 短信验证码（6位数字）       |
| newPassword | String | **是**   | 新密码，最少6位             |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "密码重置成功,请使用新密码登录",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

**测试用例表**

| 用例编号   | 测试场景       | Body                                                         | 预期结果                  |
| ---------- | -------------- | ------------------------------------------------------------ | ------------------------- |
| TC-1.3-001 | 管理员重置密码 | `{"username":"admin","role":"ADMIN","code":"从控制台获取","newPassword":"newpassword123"}` | 200，密码重置成功         |
| TC-1.3-002 | 员工重置密码   | `{"username":"E001","role":"EMPLOYEE","code":"从控制台获取","newPassword":"newpassword123"}` | 200，密码重置成功         |
| TC-1.3-003 | 验证码错误     | `{"username":"admin","role":"ADMIN","code":"999999","newPassword":"newpass123"}` | 错误，验证码错误或已过期  |
| TC-1.3-004 | 验证码过期     | 5分钟后的验证码                                              | 错误，验证码错误或已过期  |
| TC-1.3-005 | 工号不存在     | `{"username":"notexist","role":"ADMIN","code":"employee123456","newPassword":"newpass123"}` | 错误，该工号不存在        |
| TC-1.3-006 | 密码长度不足   | `{"username":"admin","role":"ADMIN","code":"employee123456","newPassword":"123"}` | 错误，密码长度不能少于6位 |
| TC-1.3-007 | 新密码为空     | `{"username":"admin","role":"ADMIN","code":"employee123456","newPassword":""}` | 错误，新密码不能为空      |
| TC-1.3-008 | 验证码为空     | `{"username":"admin","role":"ADMIN","code":"","newPassword":"newpass123"}` | 错误，验证码不能为空      |

**各测试用例 Body**

```json
// TC-1.3-001 管理员重置密码
{
  "username": "admin",
  "role": "ADMIN",
  "code": "从控制台获取",
  "newPassword": "newpassword123"
}
```

```json
// TC-1.3-002 员工重置密码
{
  "username": "E001",
  "role": "EMPLOYEE",
  "code": "从控制台获取",
  "newPassword": "newpassword123"
}
```

```json
// TC-1.3-003 验证码错误
{
  "username": "admin",
  "role": "ADMIN",
  "code": "999999",
  "newPassword": "newpass123"
}
```

**完整测试流程**

1. **第一步：发送短信验证码**

   ```
   POST {{baseUrl}}/api/auth/send-code
   Body: {"username":"admin","role":"ADMIN"}
   ```

2. **第二步：查看控制台获取验证码**（开发环境）

   - 控制台打印：`短信服务未启用，验证码: 123456`

3. **第三步：重置密码**

   ```
   POST {{baseUrl}}/api/auth/reset-password
   Body: {"username":"admin","role":"ADMIN","code":"123456","newPassword":"newpass123"}
   ```

4. **第四步：用新密码登录验证**

   ```
   POST {{baseUrl}}/api/auth/login
   Body: {"username":"admin","password":"newpass123","role":"ADMIN"}
   ```

**业务规则**

1. 必须先调用 1.2 发送验证码接口获取验证码
2. 生产环境：后端调用阿里云 `CheckSmsVerifyCode` API 核验；开发环境：比对 Redis 中的验证码
3. 验证码 5 分钟内有效，使用后失效
4. 新密码必须至少 6 位
5. 密码重置成功后自动使用 BCrypt 加密存储
6. 管理员重置调用 `adminService.resetPasswordDirect()`；员工重置调用 `employeeService.resetPassword()`

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 忘记密码页面，填写验证码和新密码后点击"重置密码"             |
| **请求构造** | `POST /api/auth/reset-password`，Body 含 username/role/code/newPassword |
| **响应处理** | 成功：提示"密码重置成功"，跳转登录页；失败：展示 `msg`       |
| **注意事项** | 前端应做密码强度提示（≥6位）；验证码输入框限制 6 位数字     |

---

### 1.4 退出登录 

**功能描述**: 用户退出登录，清除 Redis 中的 Token 与 Spring Security 上下文

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/auth/logout`
- **权限**: 🔓 ALL（已登录用户）
- **参数**: 无 Body

**请求Headers**

| Key           | Value              | Description                 |
| ------------- | ------------------ | --------------------------- |
| Authorization | Bearer {{authToken}} | JWT Token（从登录接口获取） |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "退出成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试（不带 Token / Token 格式错误时仍返回 200，业务层容错）
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

**测试用例表**

| 用例编号   | 测试场景      | 请求参数              | 预期结果                          |
| ---------- | ------------- | --------------------- | --------------------------------- |
| TC-1.4-001 | 带Token退出   | Header携带Token       | 200，退出成功，Redis中Token被清除 |
| TC-1.4-002 | 不带Token退出 | 不传Authorization     | 200，退出成功（容错处理）         |
| TC-1.4-003 | Token格式错误 | Authorization: abc123 | 200，退出成功（容错处理）         |

**各测试用例 URL**

```
// TC-1.4-001 正常退出（Headers 中携带 Authorization: Bearer {{authToken}}）
POST {{baseUrl}}/api/auth/logout

// TC-1.4-002 不带Token退出（移除 Authorization Header）
POST {{baseUrl}}/api/auth/logout

// TC-1.4-003 Token格式错误（Authorization: abc123）
POST {{baseUrl}}/api/auth/logout
```

**业务规则**

1. 后端从 Authorization Header 提取 JWT，解析出 userId 和 role，删除 Redis 中对应的 `token:{role}:{userId}` 键
2. 即使 Token 解析失败（过期、格式错误、不传）也返回成功，不影响用户体验
3. 退出后，已删除的 Token 无法再访问受保护接口（返回 401）
4. Redis Token Key 格式：`token:{role}:{userId}`，有效期 24 小时

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 用户点击"退出登录"按钮                                       |
| **请求构造** | `POST /api/auth/logout`，Header 携带当前 Token，无 Body      |
| **响应处理** | 成功：清除本地 Token 和用户信息，跳转登录页                  |
| **注意事项** | 前端需同步清除 localStorage/sessionStorage 中的 Token 和用户信息 |

---

### 1.5 获取当前用户信息 🔓

**功能描述**: 已登录用户查询自己的信息，id 从 JWT Token 中自动提取，无法查询他人数据

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/auth/me`
- **Content-Type**: 无需
- **权限**: 🔓 ALL（ADMIN / SUPER_ADMIN / EMPLOYEE 均可，只能查自己）
- **参数**: 无，id 从 Token 中自动提取

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "id": 1,
    "username": "E001",
    "name": "李明",
    "phone": "13900139001",
    "email": "liming@bank.com",
    "department": "客户服务部",
    "position": "客户经理",
    "status": "ACTIVE"
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（去掉 Authorization Header）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景         | 说明                         | 预期结果                |
| ---------- | ---------------- | ---------------------------- | ----------------------- |
| TC-1.5-001 | 员工查询自己     | Authorization: {{employeeToken}} | 200，返回 E001 信息 |
| TC-1.5-002 | 管理员查询自己   | Authorization: {{adminToken}}    | 200，返回 admin 信息 |
| TC-1.5-901 | 未登录访问       | 不传 Authorization           | 401/403，拒绝访问       |

**各测试用例 URL**

```
// TC-1.5-001 员工查询（Authorization: Bearer {{employeeToken}}）
GET {{baseUrl}}/api/auth/me

// TC-1.5-002 管理员查询（Authorization: Bearer {{adminToken}}）
GET {{baseUrl}}/api/auth/me

// TC-1.5-901 未登录（移除 Authorization Header）
GET {{baseUrl}}/api/auth/me
```

**业务规则**

1. 根据 Token 中的 `role` 自动查询 employee 表或 admin 表
2. 只能查询自己，不接受 id 参数
3. 这是"个人中心"页面使用的标准接口，与管理员操作他人的接口完全隔离

**前端集成说明**

| 场景         | 说明                                           |
| ------------ | ---------------------------------------------- |
| **调用时机** | 个人中心页面加载时                             |
| **请求构造** | `GET /api/auth/me`，仅需 Authorization Header  |
| **响应处理** | 成功：填充页面各字段；失败：跳转登录页         |

**接口备注与改进建议**

- id 全由后端从 JWT 提取，前端无法指定他人 id，安全隔离完善

---

### 1.6 更新当前用户信息 🔓

**功能描述**: 已登录用户修改自己的信息（姓名、手机号、邮箱）。强制使用 JWT Token 中的 userId，无法修改他人数据

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/auth/me`
- **Content-Type**: `application/json`
- **权限**: 🔓 ALL（ADMIN / SUPER_ADMIN / EMPLOYEE 均可，只能改自己）

**请求Body参数 (JSON)**

| 参数名     | 类型   | 是否必填 | 说明                               |
| ---------- | ------ | -------- | ---------------------------------- |
| name       | String | 否       | 姓名（不超过50字符）               |
| phone      | String | 否       | 新手机号（11位，1开头）            |
| email      | String | 否       | 新邮箱                             |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（去掉 Authorization Header）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景           | 说明                           | 预期结果                              |
| ---------- | ------------------ | ------------------------------ | ------------------------------------- |
| TC-1.6-001 | 员工更新自己       | 修改 name/phone/email          | 200，更新成功                         |
| TC-1.6-002 | 管理员更新自己     | 修改 name/phone/email          | 200，更新成功                         |
| TC-1.6-003 | 手机号格式错误     | phone 传 `"123"`               | 非200，手机号格式不正确               |
| TC-1.6-901 | 未登录访问         | 不传 Authorization             | 401/403，拒绝访问                     |

**各测试用例 Body**

```json
// TC-1.6-001 员工更新自己（Authorization: Bearer {{employeeToken}}）
{
  "name": "李明",
  "phone": "13900000001",
  "email": "liming_new@bank.com"
}
```

```json
// TC-1.6-002 管理员更新自己（Authorization: Bearer {{adminToken}}）
{
  "name": "管理员",
  "phone": "13800000002",
  "email": "admin_new@bank.com"
}
```

```json
// TC-1.6-003 手机号格式错误
{
  "phone": "123"
}
```

**业务规则**

1. 强制使用 Token 中的 userId，Body 中的 id 不生效
2. 只传要修改的字段，未传字段保持原值不变
3. 根据 Token 中的 `role` 决定更新 employee 表还是 admin 表
4. 姓名不能为空且不超过50字符，手机号需符合11位格式，邮箱需符合格式
4. 这是员工"个人中心"页面使用的标准接口，与管理员操作他人的接口完全隔离

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 个人中心页面点击"保存"按钮                                   |
| **请求构造** | `PUT /api/auth/me`，Body 仅传要修改的字段                    |
| **响应处理** | 成功：提示"保存成功"，刷新页面数据；失败：展示 `msg`         |
| **注意事项** | 不需传 id；修改成功后可重新调用 1.5 GET 接口刷新页面显示     |

**接口备注与改进建议**

- id 全由后端从 JWT 提取，前端无法恶意批量修改他人信息，安全隔离完善

---

### 1.7 修改当前用户密码 🔓

**功能描述**: 已登录用户（ADMIN / EMPLOYEE 均可）修改自己的密码。接口通过 JWT Token 识别当前用户，验证旧密码正确后才允许设置新密码。

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/auth/change-password`
- **Content-Type**: `application/json`
- **权限**: 🔓 需登录（ADMIN / EMPLOYEE 均可）

**请求Body参数 (raw JSON)**

| Key | Value示例 | Description | 校验规则 |
|-----|----------|-------------|---------|
| oldPassword | admin | 原密码，必填 | 非空，且与数据库密码匹配 |
| newPassword | newPass123 | 新密码，必填 | 非空，最少6位，不得与原密码相同 |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "密码修改成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

**测试用例表**

| 用例编号 | 测试场景 | Body关键字段 | 预期结果 |
|---------|---------|------------|----------|
| TC-1.7-001 | 正常修改密码 | oldPassword=admin, newPassword=newPass123 | 200，密码修改成功 |
| TC-1.7-002 | 原密码为空 | oldPassword缺失, newPassword=newPass123 | 错误，原密码不能为空 |
| TC-1.7-003 | 新密码为空 | oldPassword=admin, newPassword缺失 | 错误，新密码不能为空 |
| TC-1.7-004 | 新密码少于6位 | oldPassword=admin, newPassword=123 | 错误，新密码不能少于6位 |
| TC-1.7-005 | 新旧密码相同 | oldPassword=admin, newPassword=admin | 错误，新密码不能与原密码相同 |
| TC-1.7-006 | 原密码不正确 | oldPassword=wrongPwd, newPassword=newPass123 | 错误，原密码不正确 |

**各测试用例 Body**

```json
// TC-1.7-001 正常修改密码
{
  "oldPassword": "admin",
  "newPassword": "newPass123"
}
```

```json
// TC-1.7-002 原密码为空
{
  "newPassword": "newPass123"
}
```

```json
// TC-1.7-003 新密码为空
{
  "oldPassword": "admin"
}
```

```json
// TC-1.7-004 新密码少于6位
{
  "oldPassword": "admin",
  "newPassword": "123"
}
```

```json
// TC-1.7-005 新旧密码相同
{
  "oldPassword": "admin",
  "newPassword": "admin"
}
```

```json
// TC-1.7-006 原密码不正确
{
  "oldPassword": "wrongPwd",
  "newPassword": "newPass123"
}
```

**业务规则**

1. 用户身份从 JWT Token 自动识别，无需传 id
2. 必须先验证旧密码正确，才允许设置新密码
3. 新密码长度最少 6 位
4. 新密码不能与旧密码相同
5. EMPLOYEE 更新 employee 表，ADMIN 更新 admin 表（由后端自动判断）

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 个人中心页面点击"修改密码"按钮，填写旧密码和新密码后提交 |
| **请求构造** | `PUT /api/auth/change-password`，Body 传 `oldPassword` 和 `newPassword` |
| **响应处理** | 成功：`ElMessage.success('密码修改成功')`，清空输入并可引导重新登录；失败：`ElMessage.error(res.msg)` |
| **注意事项** | 前端可增加"确认新密码"字段做二次确认；修改成功后建议清除本地 Token 并跳转登录页 |

**接口备注与改进建议**

- 该接口与 1.3 重置密码不同：1.3 通过邮箱验证码重置（忘记密码场景），1.7 通过旧密码验证修改（已登录场景）
- 密码修改后当前 Token 仍然有效（未做 Token 失效处理），如需强制重新登录可由前端主动清除 Token

## 二、员工管理模块 (EmployeeController)

**Controller文件**: `com.example.controller.EmployeeController`  
**模块说明**: 管理员对员工账号进行全生命周期管理，包括分页查询、详情查询、新增、更新、删除、密码重置以及通用统计。  
**权限说明**:

- 🔐 本模块所有接口均需要 **ADMIN / SUPER_ADMIN** 权限
- 员工（EMPLOYEE）访问本模块任意接口均应返回 403

### 三个仍存在的已知限制

**① 无 DTO / `@Valid`（中等）**
Controller 直接接收 [Employee](vscode-file://vscode-app/e:/software/Microsoft VS Code/07ff9d6178/resources/app/out/vs/code/electron-browser/workbench/workbench.html) 实体，验证逻辑全在 Service 手动 `if`。功能上是等价的，但违反分层原则——实体类携带了它不应该关心的 Web 层约束，将来实体加字段时容易忘记同步校验。毕设范围内可接受，生产应用需重构。

**② [/update](vscode-file://vscode-app/e:/software/Microsoft VS Code/07ff9d6178/resources/app/out/vs/code/electron-browser/workbench/workbench.html) 路径不符合 REST 惯例（低）**
标准 REST 是 [PUT /api/employee/{id}](vscode-file://vscode-app/e:/software/Microsoft VS Code/07ff9d6178/resources/app/out/vs/code/electron-browser/workbench/workbench.html)，当前是 [PUT /api/employee/update](vscode-file://vscode-app/e:/software/Microsoft VS Code/07ff9d6178/resources/app/out/vs/code/electron-browser/workbench/workbench.html)（id 在 Body 里）。两种都能工作，但 [/update](vscode-file://vscode-app/e:/software/Microsoft VS Code/07ff9d6178/resources/app/out/vs/code/electron-browser/workbench/workbench.html) 是 RPC 风格，混在 REST 路由里显得不一致。与之对比，[/reset-password/{id}](vscode-file://vscode-app/e:/software/Microsoft VS Code/07ff9d6178/resources/app/out/vs/code/electron-browser/workbench/workbench.html) 用 Path Variable 反而更标准。

**③ [/count](vscode-file://vscode-app/e:/software/Microsoft VS Code/07ff9d6178/resources/app/out/vs/code/electron-browser/workbench/workbench.html) 不是消费场景聚合（低）**
如上一轮分析——它是过滤工具，必须前端自己组装多次请求才能画出仪表盘。在没有真实仪表盘页面的情况下可接受，一旦有汇总展示需求就需要改成 `/stats`）。

### 2.1 分页查询员工 🔐

**功能描述**: 分页查询员工列表，支持按工号、姓名、手机号、部门、职位、状态进行筛选。全量查询请使用 `2.8 GET /api/employee/list`。

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/employee/page`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求参数 (Query String)**

| 参数名     | 类型    | 是否必填 | 默认值 | 说明                                |
| ---------- | ------- | -------- | ------ | ----------------------------------- |
| pageNum    | Integer | 否       | 1      | 当前页码，从 1 开始                 |
| pageSize   | Integer | 否       | 10     | 每页条数，最大 200                  |
| username   | String  | 否       | —      | 工号模糊查询                        |
| name       | String  | 否       | —      | 姓名模糊查询                        |
| phone      | String  | 否       | —      | 手机号模糊查询                      |
| department | String  | 否       | —      | 部门模糊查询                        |
| position   | String  | 否       | —      | 职位模糊查询                        |
| status     | String  | 否       | —      | 状态精确匹配：`ACTIVE` / `INACTIVE` |
| sortBy     | String  | 否       | —      | 排序字段: id, username, name, department, position, status, birth, hireDate, phone |
| sortOrder  | String  | 否       | desc   | 排序方向: asc / desc                |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "pageNum": 1,
    "pageSize": 10,
    "total": 11,
    "pages": 2,
    "list": [
      {
        "id": 1,
        "username": "E001",
        "name": "李明",
        "phone": "13900139001",
        "email": "liming@bank.com",
        "sex": "男",
        "birth": "1990-05-15",
        "avatar": null,
        "department": "客户服务部",
        "position": "客户经理",
        "hireDate": "2020-03-01",
        "role": "EMPLOYEE",
        "status": "ACTIVE"
      }
    ]
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景              | URL关键参数                                            | 预期结果                                                 |
| ---------- | --------------------- | ------------------------------------------------------ | -------------------------------------------------------- |
| TC-2.1-001 | 基础分页              | `pageNum=1&pageSize=10`                                | 200，返回分页对象，字段完整                              |
| TC-2.1-002 | 按工号模糊查询        | `username=E00&pageNum=1&pageSize=10`                   | 200，list 中记录工号均命中                               |
| TC-2.1-003 | 按姓名模糊查询        | `name=李&pageNum=1&pageSize=10`                        | 200，list 中姓名均命中                                   |
| TC-2.1-004 | 按部门筛选            | `department=客户服务部&pageNum=1&pageSize=10`          | 200，返回指定部门员工                                    |
| TC-2.1-005 | 按职位筛选            | `position=客户经理&pageNum=1&pageSize=10`              | 200，返回指定职位员工                                    |
| TC-2.1-006 | 按状态筛选            | `status=ACTIVE&pageNum=1&pageSize=10`                  | 200，list 中状态均为 ACTIVE                              |
| TC-2.1-007 | 按手机号模糊查询      | `phone=139&pageNum=1&pageSize=10`                      | 200，list 中记录手机号均命中                             |
| TC-2.1-008 | 组合筛选              | `name=李&phone=139&status=ACTIVE&pageNum=1&pageSize=5` | 200，组合条件同时生效                                    |
| TC-2.1-009 | 全量模式(all=true)    | `all=true`                                             | 200，返回全部匹配记录                                    |
| TC-2.1-010 | 全量模式(pageSize=-1) | `pageNum=1&pageSize=-1`                                | 200，返回全部匹配记录                                    |
| TC-2.1-101 | 超大页码              | `pageNum=999&pageSize=10`                              | 200，`list=[]`，`total/pages` 正常                       |
| TC-2.1-201 | 非法 pageNum          | `pageNum=0&pageSize=10`                                | 错误，`pageNum必须大于等于1`                             |
| TC-2.1-202 | 非法 pageSize         | `pageNum=1&pageSize=0`                                 | 错误，`pageSize必须大于等于1，或使用pageSize=-1查询全量` |
| TC-2.1-901 | 员工越权访问          | Authorization覆盖为 `{{employeeToken}}`                | 403 权限不足                                             |

**各测试用例 URL**

```
// TC-2.1-001 基础分页
GET {{baseUrl}}/api/employee/page?pageNum=1&pageSize=10

// TC-2.1-002 按工号模糊查询
GET {{baseUrl}}/api/employee/page?pageNum=1&pageSize=10&username=E00

// TC-2.1-003 按姓名模糊查询
GET {{baseUrl}}/api/employee/page?pageNum=1&pageSize=10&name=李

// TC-2.1-004 按部门筛选
GET {{baseUrl}}/api/employee/page?pageNum=1&pageSize=10&department=客户服务部

// TC-2.1-005 按职位筛选
GET {{baseUrl}}/api/employee/page?pageNum=1&pageSize=10&position=客户经理

// TC-2.1-006 按状态筛选
GET {{baseUrl}}/api/employee/page?pageNum=1&pageSize=10&status=ACTIVE

// TC-2.1-007 按手机号模糊查询
GET {{baseUrl}}/api/employee/page?pageNum=1&pageSize=10&phone=139

// TC-2.1-008 组合筛选
GET {{baseUrl}}/api/employee/page?pageNum=1&pageSize=5&name=李&phone=139&status=ACTIVE

// TC-2.1-101 超大页码
GET {{baseUrl}}/api/employee/page?pageNum=999&pageSize=10

// TC-2.1-201 非法 pageNum
GET {{baseUrl}}/api/employee/page?pageNum=0&pageSize=10

// TC-2.1-202 非法 pageSize
GET {{baseUrl}}/api/employee/page?pageNum=1&pageSize=0

// TC-2.1-901 员工越权访问（Authorization 覆盖为 {{employeeToken}}）
GET {{baseUrl}}/api/employee/page?pageNum=1&pageSize=10
```

**业务规则**

1. 所有筛选条件均为可选，不传则返回全部员工（分页）
2. `username/name/phone/department/position` 使用 LIKE 模糊匹配；`status` 为精确匹配
3. `pageNum >= 1` 且 `pageSize` 在 1–200 之间
4. 返回结果按 `id DESC` 排序，最新插入的数据排在前面
5. `password` 字段不出现在任何响应记录中
6. 全量查询请使用 `2.8 GET /api/employee/list`

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 员工管理页面初始化、筛选条件变更、点击搜索、翻页或切换每页条数时 |
| **请求构造** | 将 `pageNum/pageSize/username/name/phone/department/position/status` 组装为 Query String；空值不传 |
| **响应处理** | 成功：渲染表格和分页组件；失败：保留当前表格并提示 `msg`     |
| **注意事项** | 下拉选择场景请调用 `2.8 GET /api/employee/list`；分页接口仅用于分页展示 |

**接口备注与改进建议**

- **已知限制**：当前固定 `id DESC` 排序，不支持按部门、状态、入职日期自定义排序
- **潜在改进**：增加 `sortBy/sortOrder` 和时间范围筛选参数
- **前后端约定**：分页接口不支持全量模式，不需传入 `all` 参数

---

### 2.2 根据ID查询员工 🔐

**功能描述**: 根据员工 ID 精确查询员工详情，常用于编辑前回填和详情查看。

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/employee/{id}`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求参数 (Path Variable)**

| 参数名 | 类型    | 是否必填 | 说明    |
| ------ | ------- | -------- | ------- |
| id     | Integer | 是       | 员工 ID |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "id": 1,
    "username": "E001",
    "name": "李明",
    "phone": "13900139001",
    "email": "liming@bank.com",
    "sex": "男",
    "birth": "1990-05-15",
    "avatar": null,
    "department": "客户服务部",
    "position": "客户经理",
    "hireDate": "2020-03-01",
    "role": "EMPLOYEE",
    "status": "ACTIVE"
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景     | URL                                     | 预期结果                              |
| ---------- | ------------ | --------------------------------------- | ------------------------------------- |
| TC-2.2-001 | 查询存在员工 | `/api/employee/1`                       | 200，返回完整员工详情，无 password    |
| TC-2.2-201 | 员工ID不存在 | `/api/employee/9999`                    | 错误，`员工不存在`                    |
| TC-2.2-202 | 非法ID类型   | `/api/employee/abc`                     | 错误，`参数类型错误: id 应为 Integer` |
| TC-2.2-901 | 员工越权访问 | Authorization覆盖为 `{{employeeToken}}` | 403 权限不足                          |

**各测试用例 URL**

```
// TC-2.2-001 查询存在员工
GET {{baseUrl}}/api/employee/1

// TC-2.2-201 员工ID不存在
GET {{baseUrl}}/api/employee/9999

// TC-2.2-202 非法ID类型
GET {{baseUrl}}/api/employee/abc

// TC-2.2-901 员工越权访问（Authorization 覆盖为 {{employeeToken}}）
GET {{baseUrl}}/api/employee/1
```

**业务规则**

1. `id` 为必填路径参数
2. 目标员工不存在时返回业务错误“员工不存在”
3. 详情接口不返回 `password` 字段
4. 本接口仅面向管理员管理场景，员工本人信息不通过本接口获取

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 点击列表行“查看详情”或“编辑”按钮时                           |
| **请求构造** | 从表格当前行读取 `id` 并拼接到 Path 中                       |
| **响应处理** | 成功：填充详情抽屉或编辑表单；失败：提示 `msg` 并关闭当前弹层 |
| **注意事项** | 建议每次打开编辑弹窗重新请求，避免使用过期缓存数据           |

**接口备注与改进建议**

- **已知限制**：当前仅支持单条详情查询，不支持批量回显
- **潜在改进**：若后续存在批量编辑场景，可增加批量详情接口
- **前后端约定**：若目标记录不存在，前端应中止编辑流程，不应以空对象继续渲染

---

### 2.3 添加员工 🔐

**功能描述**: 新增员工账号。后端会校验必填字段和工号唯一性，并在未显式传值时自动设置 `role=EMPLOYEE`、`status=ACTIVE`。

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/employee/add`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求Body参数 (JSON)**

| 参数名     | 类型   | 是否必填 | 默认值   | 说明                           |
| ---------- | ------ | -------- | -------- | ------------------------------ |
| username   | String | **是**   | —        | 工号，全局唯一                 |
| password   | String | **是**   | —        | 初始密码（明文传入，后端加密） |
| name       | String | **是**   | —        | 姓名                           |
| phone      | String | 否       | null     | 手机号                         |
| email      | String | 否       | null     | 邮箱                           |
| sex        | String | 否       | null     | 性别                           |
| birth      | String | 否       | null     | 出生日期                       |
| avatar     | String | 否       | null     | 头像                           |
| department | String | 否       | null     | 部门                           |
| position   | String | 否       | null     | 职位                           |
| hireDate   | String | 否       | null     | 入职日期                       |
| role       | String | 否       | EMPLOYEE | 不传时后端自动设为 EMPLOYEE    |
| status     | String | 否       | ACTIVE   | 不传时后端自动设为 ACTIVE      |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "添加员工成功",
  "data": {
    "id": 15
  }
}
```

> 💡 **返回结构说明**：`data.id` 为新建员工的自增主键，前端可用于立即跳转详情页或属高消息显示，无需在成功后再次分页查询。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景         | Body关键字段                            | 预期结果                               |
| ---------- | ---------------- | --------------------------------------- | -------------------------------------- |
| TC-2.3-001 | 完整信息添加     | 全字段合法                              | 200，添加成功，data.id 为新员工 id               |
| TC-2.3-002 | 最小必填添加     | `username + password + name`            | 200，添加成功，avatar 自动填充默认头像 |
| TC-2.3-101 | 使用默认角色状态 | 不传 `role/status`                      | 200，后端默认 `EMPLOYEE/ACTIVE`        |
| TC-2.3-201 | 工号重复         | `username=E001`                         | 错误，`工号已存在`                     |
| TC-2.3-202 | 工号为空         | `username=""`                           | 错误，`工号不能为空`                   |
| TC-2.3-203 | 密码为空         | `password=""`                           | 错误，`密码不能为空`                   |
| TC-2.3-204 | 姓名为空         | `name=""`                               | 错误，`姓名不能为空`                   |
| TC-2.3-205 | 密码过短         | `password="123"`                        | 错误，`密码长度不能少于6位`            |
| TC-2.3-206 | 手机号格式错误   | `phone="1234"`                          | 错误，`手机号格式不正确`               |
| TC-2.3-207 | 邮箱格式错误     | `email="notanemail"`                    | 错误，`邮箱格式不正确`                 |
| TC-2.3-901 | 员工越权访问     | Authorization覆盖为 `{{employeeToken}}` | 403 权限不足                           |

**各测试用例 Body**

```json
// TC-2.3-001 完整信息添加
{
  "username": "E099",
  "password": "employee123456",
  "name": "测试员工完整",
  "phone": "13812345678",
  "email": "test099@bank.com",
  "sex": "男",
  "birth": "1995-01-01",
  "department": "技术部",
  "position": "测试工程师",
  "hireDate": "2024-01-01"
}
```

```json
// TC-2.3-002 最小必填添加（avatar 将自动填充默认头像）
{
  "username": "E098",
  "password": "employee123456",
  "name": "最小信息员工"
}
```

```json
// TC-2.3-101 使用默认角色状态（不传 role/status，后端应自动填充 EMPLOYEE/ACTIVE）
{
  "username": "E093",
  "password": "employee123456",
  "name": "默认角色员工"
}
```

```json
// TC-2.3-201 工号重复
{
  "username": "E001",
  "password": "employee123456",
  "name": "重复工号测试"
}
```

```json
// TC-2.3-202 工号为空
{
  "username": "",
  "password": "employee123456",
  "name": "空工号测试"
}
```

```json
// TC-2.3-203 密码为空
{
  "username": "E097",
  "password": "",
  "name": "空密码测试"
}
```

```json
// TC-2.3-204 姓名为空
{
  "username": "E096",
  "password": "employee123456",
  "name": ""
}
```

```json
// TC-2.3-205 密码过短
{
  "username": "E094",
  "password": "123",
  "name": "短密码员工"
}
```

```json
// TC-2.3-206 手机号格式错误
{
  "username": "E094",
  "password": "employee123456",
  "name": "格式测试",
  "phone": "1234"
}
```

```json
// TC-2.3-207 邮箱格式错误
{
  "username": "E094",
  "password": "employee123456",
  "name": "格式测试",
  "email": "notanemail"
}
```

```json
// TC-2.3-901 权限测试（Authorization 覆盖为 {{employeeToken}}）
{
  "username": "E095",
  "password": "employee123456",
  "name": "权限测试员工"
}
```

**业务规则**

1. `username`、`password`、`name` 为必填字段
2. `username` 必须全局唯一，重复时返回“工号已存在”
3. `password` 最短 6 位，不足时返回"密码长度不能少于6位"
4. `phone` 若传入，必须符合中国大陆手机号格式（1 开头 11 位）
5. `email` 若传入，必须符合基本邮箱格式（含 `@` 和合法域名后缀）
6. 若未传 `role`，后端自动设置为 `EMPLOYEE`
7. 若未传 `status`，后端自动设置为 `ACTIVE`
8. 若未传 `avatar`，后端自动设置默认头像
9. `password` 以明文传入，后端使用 BCrypt 加密后存储
10. 响应不返回任何密码信息

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 点击“新增员工”按钮，填写表单后提交                           |
| **请求构造** | 从新增表单中收集字段组成 JSON；建议前端先校验必填项          |
| **响应处理** | 成功：提示“添加成功”，关闭弹窗并刷新 2.1 列表；失败：展示 `msg` |
| **注意事项** | 表单中不要暴露 `role/status` 给普通场景用户；密码输入框提交后应立即清空 |

**接口备注与改进建议**

- **已实现校验**：密码最短 6 位；手机号满足大陆格式（`^1[3-9]\d{9}$`）；邮箱满足基本格式
- **已实现默认头像**：未传 `avatar` 时后端自动填充 `http://localhost:8888/default-avatar.png`
- **潜在改进**：可增加工号格式规则（如强制 `E` 开头）；生产环境默认头像 URL 应改为域名
- **前后端约定**：日期字段统一使用 `hireDate` 驼峰命名，前端不要传 `hire_date`

---

### 2.4 更新员工信息 🔐

**功能描述**: 更新员工基础信息。旧版状态切换接口已并入本接口，通过传入 `status` 实现启用/禁用。`username` 与 `password` 不属于本接口的更新范围，即使传入也会被忽略。

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/employee/update`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求Body参数 (JSON)**

| 参数名     | 类型    | 是否必填 | 说明                         |
| ---------- | ------- | -------- | ---------------------------- |
| id         | Integer | **是**   | 目标员工 ID                  |
| name       | String  | 否       | 姓名                         |
| phone      | String  | 否       | 手机                         |
| email      | String  | 否       | 邮箱                         |
| sex        | String  | 否       | 性别                         |
| birth      | String  | 否       | 出生日期                     |
| avatar     | String  | 否       | 头像                         |
| department | String  | 否       | 部门                         |
| position   | String  | 否       | 职位                         |
| hireDate   | String  | 否       | 入职日期                     |
| status     | String  | 否       | 仅支持 `ACTIVE` / `INACTIVE` |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "更新员工成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景      | Body关键字段                            | 预期结果                             |
| ---------- | ------------- | --------------------------------------- | ------------------------------------ |
| TC-2.4-001 | 更新多个字段  | `id + phone + department + position`    | 200，更新成功                        |
| TC-2.4-002 | 仅更新单字段  | `id + department`                       | 200，更新成功                        |
| TC-2.4-003 | 禁用员工      | `id + status=INACTIVE`                  | 200，更新成功                        |
| TC-2.4-004 | 启用员工      | `id + status=ACTIVE`                    | 200，更新成功                        |
| TC-2.4-101 | 空更新(no-op) | 仅传 `id`                               | 200，不报错                          |
| TC-2.4-201 | 员工ID不存在  | `id=9999`                               | 错误，`员工不存在`                   |
| TC-2.4-202 | 缺少ID        | 不传 `id`                               | 错误，`员工ID不能为空`               |
| TC-2.4-203 | 状态非法值    | `status=DISABLED`                       | 错误，`状态值必须为ACTIVE或INACTIVE` |
| TC-2.4-901 | 员工越权访问  | Authorization覆盖为 `{{employeeToken}}` | 403 权限不足                         |

**各测试用例 Body**

```json
// TC-2.4-001 更新多个字段
{
  "id": 3,
  "phone": "13900000003",
  "email": "zhangwei_new@bank.com",
  "department": "市场部",
  "position": "高级信贷员"
}
```

```json
// TC-2.4-002 仅更新单字段
{
  "id": 4,
  "department": "技术部"
}
```

```json
// TC-2.4-003 禁用员工
{
  "id": 3,
  "status": "INACTIVE"
}
```

```json
// TC-2.4-004 启用员工
{
  "id": 3,
  "status": "ACTIVE"
}
```

```json
// TC-2.4-101 空更新(no-op)
{
  "id": 3
}
```

```json
// TC-2.4-201 员工ID不存在
{
  "id": 9999,
  "department": "市场部"
}
```

```json
// TC-2.4-202 缺少ID
{
  "department": "市场部"
}
```

```json
// TC-2.4-203 状态非法值
{
  "id": 3,
  "status": "DISABLED"
}
```

```json
// TC-2.4-901 权限测试（Authorization 覆盖为 {{employeeToken}}）
{
  "id": 3,
  "department": "市场部"
}
```

**业务规则**

1. `id` 为必填字段，其余字段均为可选，不传则不更新
2. 更新接口采用补丁式更新，仅对非 null 字段生效
3. `status` 若传入，仅允许 `ACTIVE` 或 `INACTIVE`
4. `username` 与 `password` 即使传入也会被接口忽略，不会写入数据库；修改密码请使用 2.7 重置密码接口
5. 旧版状态接口已下线，启用/禁用统一通过本接口完成

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 编辑员工资料后点击保存；或列表中切换启用/禁用状态时          |
| **请求构造** | 传 `id` + 已修改字段；状态切换场景仅传 `id + status`         |
| **响应处理** | 成功：提示“更新成功”并刷新列表/详情；失败：提示 `msg` 并回滚表单状态 |
| **注意事项** | `username`/`password` 字段无需在请求中携带，后端会忽略；密码修改请调用 2.7 接口 |

**接口备注与改进建议**

- **已知限制**：更新成功后不返回最新员工对象，前端通常还需重新拉取详情或刷新列表
- **潜在改进**：可考虑返回更新后的员工实体，减少一次额外请求
- **前后端约定**：状态切换统一走 `/api/employee/update`，不得继续使用旧 `/status/{id}`

---

### 2.5 批量删除员工 

**功能描述**: 批量物理删除员工记录。单条删除传入 `ids=[id]` 即可，**删除前会检查待删员工是否存在报名记录**，存在则拒绝删除。该操作不可恢复，建议仅对测试数据或确认废弃数据执行。

**接口信息**

- **请求方法**: `DELETE`
- **请求路径**: `{{baseUrl}}/api/employee/batch`
- **Content-Type**: `application/json`
- **权限**:  ADMIN + SUPER_ADMIN

**请求 Body (JSON)**

| 参数名 | 类型      | 是否必填 | 说明                          |
| ------ | --------- | -------- | ----------------------------- |
| ids    | Integer[] | **是**   | 待删员工 ID 列表，最多 100 条 |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "删除成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                 | Body                                    | 预期结果                                   |
| ---------- | ------------------------ | --------------------------------------- | ------------------------------------------ |
| TC-2.5-001 | 单条删除（无报名记录）   | `{"ids": [12]}`                         | 200，删除成功                              |
| TC-2.5-002 | 批量删除（均无报名记录） | `{"ids": [13, 14]}`                     | 200，批量删除成功                          |
| TC-2.5-201 | 含不存在的员工 ID        | `{"ids": [9999]}`                       | 错误，`员工不存在，id=9999`                |
| TC-2.5-202 | 员工存在报名记录         | `{"ids": [1]}`（id=1 有报名记录）       | 错误，`员工[李明]存在N条报名记录，无法删除` |
| TC-2.5-203 | ids 为空数组             | `{"ids": []}`                           | 错误，`ids不能为空`                        |
| TC-2.5-204 | 超过 100 条              | ids 含 101 个元素                       | 错误，`单次最多删除100条`                  |
| TC-2.5-901 | 员工越权访问             | Authorization覆盖为 `{{employeeToken}}` | 403 权限不足                               |

**各测试用例 Body**

```json
// TC-2.5-001 单条删除（需先新增一个无报名记录的员工，取其 id）
{
  "ids": [12]
}
```

```json
// TC-2.5-002 批量删除
{
  "ids": [13, 14]
}
```

```json
// TC-2.5-201 含不存在的员工 ID
{
  "ids": [9999]
}
```

```json
// TC-2.5-202 员工存在报名记录（使用种子数据中有报名的员工 id）
{
  "ids": [1]
}
```

```json
// TC-2.5-203 ids 为空数组
{
  "ids": []
}
```

```json
// TC-2.5-901 权限测试（Authorization 覆盖为 {{employeeToken}}）
{
  "ids": [12]
}
```

**业务规则**

1. 删除为物理删除，一旦成功不可恢复
2. `ids` 数组不能为空；单次上限 100 条
3. **级联校验**：删除前对每个 id 检查 `employee_course` 表中是否存在非 `DROPPED` 状态的报名记录，存在则返回错误并回滚整个事务
4. 任一 id 不存在则整体失败并回滚（事务保证原子性）
5. 出于安全考虑，生产环境推荐先通过 2.4 设置 `status=INACTIVE` 停用账号，再删除

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 列表行点击"删除"（单选）或勾选多行后点击"批量删除"，在确认框二次确认后 |
| **请求构造** | 将选中行的 `id` 组成数组放入 `{"ids": [...]}` Body 发起 DELETE 请求 |
| **响应处理** | 成功：提示"删除成功"并刷新当前页；失败：提示 `msg`，不影响列表 |
| **注意事项** | 删除不可逆，前端必须二次确认；批量操作提交后禁用按钮防止重复触发 |

**接口备注与改进建议**

- **已知限制**：当前无软删除或回收站机制，误删无法恢复
- **潜在改进**：引入逻辑删除字段和恢复机制
- **前后端约定**：单条删除是 `ids=[id]` 的特例，前端无需单独维护两个删除接口

---
### 2.6 重置员工密码 🔐

**功能描述**: 将指定员工密码重置为 `employee123456`。后端完成加密存储，并在通知服务可用时尝试发送站内通知。

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/employee/reset-password/{id}`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求参数 (Path Variable)**

| 参数名 | 类型    | 是否必填 | 说明    |
| ------ | ------- | -------- | ------- |
| id     | Integer | 是       | 员工 ID |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "密码已重置为employee123456",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景         | URL / Body                              | 预期结果                              |
| ---------- | ---------------- | --------------------------------------- | ------------------------------------- |
| TC-2.6-001 | 重置存在员工密码 | `PUT /api/employee/reset-password/1`    | 200，密码重置成功                     |
| TC-2.6-201 | 员工ID不存在     | `PUT /api/employee/reset-password/9999` | 错误，`员工不存在`                    |
| TC-2.6-202 | 非法ID类型       | `PUT /api/employee/reset-password/abc`  | 错误，`参数类型错误: id 应为 Integer` |
| TC-2.6-901 | 员工越权访问     | Authorization覆盖为 `{{employeeToken}}` | 403 权限不足                          |

**各测试用例 URL 与 Body**

```
// TC-2.6-001 重置存在员工密码
PUT {{baseUrl}}/api/employee/reset-password/1

// TC-2.6-201 员工ID不存在
PUT {{baseUrl}}/api/employee/reset-password/9999

// TC-2.6-202 非法ID类型
PUT {{baseUrl}}/api/employee/reset-password/abc

// TC-2.6-901 员工越权访问（Authorization 覆盖为 {{employeeToken}}）
PUT {{baseUrl}}/api/employee/reset-password/1
```

**业务规则**

1. 默认重置密码固定为 `employee123456`
2. 新密码由后端加密存储，不会明文落库
3. 目标员工不存在时返回业务错误
4. 通知发送失败不影响主流程成功响应
5. 本接口不支持指定自定义新密码

**前端集成说明**

| 场景         | 说明                                                     |
| ------------ | -------------------------------------------------------- |
| **调用时机** | 列表点击“重置密码”后，在确认框确认执行                   |
| **请求构造** | 仅需传入目标员工 `id`，无需 Body                         |
| **响应处理** | 成功：提示“密码已重置为employee123456”；失败：展示 `msg` |
| **注意事项** | 建议在成功提示中明确要求操作者通知员工尽快修改密码       |

**接口备注与改进建议**

- **已知限制**：固定重置值在高安全场景下灵活性不足
- **潜在改进**：支持管理员输入临时密码，或启用“首次登录强制改密”机制
- **前后端约定**：前端不应硬编码成功文案中的密码值，应以接口返回 `msg` 为准

---

### 2.7 通用统计员工数量 🔐

**功能描述**: 按多条件组合统计员工数量，支持按部门、职位、性别、状态任意组合过滤。四个参数均可选；**不传任何参数时返回全部员工总数**。

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/employee/count`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求参数 (Query String)**

| 参数名     | 类型   | 是否必填 | 说明                                                  |
| ---------- | ------ | -------- | ----------------------------------------------------- |
| department | String | 否       | 部门名称，精确匹配，如"客户服务部"                    |
| position   | String | 否       | 职位名称，精确匹配，如"客户经理"                      |
| sex        | String | 否       | 性别，仅支持 `男` 或 `女`                             |
| status     | String | 否       | 状态，仅支持 `ACTIVE` 或 `INACTIVE`；不传则不过滤状态 |

> 💡 多个参数同时传入时取交集（AND 条件）。不传更多参数则统计范围更大，全不传则统计所有角色为 EMPLOYEE 的员工总数。

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "department": "客户服务部",
    "position": "客户经理",
    "sex": null,
    "status": "ACTIVE",
    "count": 2
  }
}
```

> 💡 **返回结构说明**：`data` 回显所有传入的过滤条件（未传的字段为 `null`）及结果 `count`，便于前端统计卡片或图表组件复用。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景             | Query 参数                                       | 预期结果                           |
| ---------- | -------------------- | ------------------------------------------------ | ---------------------------------- |
| TC-2.7-001 | 仅按部门统计         | `department=客户服务部`                          | 200，返回该部门员工总数            |
| TC-2.7-002 | 仅按职位统计         | `position=客户经理`                              | 200，返回该职位员工总数            |
| TC-2.7-003 | 部门+职位联合统计    | `department=客户服务部&position=客户经理`        | 200，返回该部门中该职位的员工数    |
| TC-2.7-004 | 加入性别过滤         | `department=客户服务部&position=客户经理&sex=男` | 200，返回符合三个条件的员工数      |
| TC-2.7-005 | 加入状态过滤（在职） | `department=客户服务部&status=ACTIVE`            | 200，返回该部门在职员工数          |
| TC-2.7-006 | 状态过滤（离职）     | `position=客户经理&status=INACTIVE`              | 200，返回该职位已离职员工数        |
| TC-2.7-007 | 仅按性别统计         | `sex=女`                                         | 200，返回全部女性员工数            |
| TC-2.7-101 | 结果为零             | `department=不存在部门`                          | 200，`count=0`                     |
| TC-2.7-201 | 不传任何参数         | （无参数）                                       | 错误，`至少需要指定一个统计条件`   |
| TC-2.7-202 | 性别非法值           | `sex=Unknown`                                    | 错误，`性别只能为男或女`           |
| TC-2.7-203 | 状态非法值           | `status=DISABLED`                                | 错误，`状态只能为ACTIVE或INACTIVE` |
| TC-2.7-901 | 员工越权访问         | Authorization覆盖为 `{{employeeToken}}`          | 403 权限不足                       |

**各测试用例 URL**

```
// TC-2.7-001 仅按部门统计
GET {{baseUrl}}/api/employee/count?department=客户服务部

// TC-2.7-002 仅按职位统计
GET {{baseUrl}}/api/employee/count?position=客户经理

// TC-2.7-003 部门+职位联合统计
GET {{baseUrl}}/api/employee/count?department=客户服务部&position=客户经理

// TC-2.7-004 加入性别过滤
GET {{baseUrl}}/api/employee/count?department=客户服务部&position=客户经理&sex=男

// TC-2.7-005 加入状态过滤（在职）
GET {{baseUrl}}/api/employee/count?department=客户服务部&status=ACTIVE

// TC-2.7-006 状态过滤（离职）
GET {{baseUrl}}/api/employee/count?position=客户经理&status=INACTIVE

// TC-2.7-007 仅按性别统计
GET {{baseUrl}}/api/employee/count?sex=女

// TC-2.7-008 不传任何参数（返回全部员工总数）
GET {{baseUrl}}/api/employee/count

// TC-2.7-101 结果为零
GET {{baseUrl}}/api/employee/count?department=不存在部门

// TC-2.7-201 性别非法值
GET {{baseUrl}}/api/employee/count?sex=Unknown

// TC-2.7-202 状态非法值
GET {{baseUrl}}/api/employee/count?status=DISABLED

// TC-2.7-901 员工越权访问（Authorization 覆盖为 {{employeeToken}}）
GET {{baseUrl}}/api/employee/count?department=客户服务部
```

**业务规则**

1. `department`、`position`、`sex`、`status` 均为可选；**不传任何参数时返回所有 EMPLOYEE 角色员工的总数**
2. 多个参数同时传入时取交集（AND 条件），例如传 `department` + `position` 即统计该部门中该职位的人数
3. `sex` 若传入，仅接受 `男` 或 `女`
4. `status` 若传入，仅接受 `ACTIVE` 或 `INACTIVE`；不传时不过滤状态（统计在职+离职）
5. 条件不匹配任何记录时不报错，返回 `count=0`

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 统计卡片、概览面板、图表维度切换时                           |
| **请求构造** | 各过滤字段由独立下拉框或输入框提供，未选则不传对应参数       |
| **响应处理** | 成功：更新统计数字或图表；失败：展示空态并提示 `msg`         |
| **注意事项** | `sex` 和 `status` 应由前端枚举选项控制，避免用户输入任意字符串 |

**接口备注**

- 本接口支持部门×职位×性别×状态的任意组合，覆盖单条件和多条件并发统计场景
- 不传 `status` 时统计范围包含全体员工（在职+离职），如需仅统计在职请显式传 `status=ACTIVE`

### 2.8 全量查询员工列表 🔐

**功能描述**: 返回所有在职（`status=ACTIVE`）员工列表，不分页。专用于下拉选择、选人组件等需要完整列表的场景。

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/employee/list`
- **权限**:  ADMIN + SUPER_ADMIN

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "id": 1,
      "username": "E001",
      "name": "李明",
      "department": "客户服务部",
      "position": "客户经理",
      "status": "ACTIVE"
    }
  ]
}
```

>  **返回结构说明**：`data` 为数组（`List<Employee>`），不含分页包装。仅返回 `status=ACTIVE` 的在职员工，已停用员工不出现在下拉选项中。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                 | URL                              | 预期结果                                    |
| ---------- | ------------------------ | -------------------------------- | ------------------------------------------- |
| TC-2.8-001 | 正常返回在职员工列表     | `GET /api/employee/list`         | 200，data 为数组，所有元素 status=ACTIVE    |
| TC-2.8-101 | 全部员工已停用（边界）   | 数据库无 ACTIVE 员工时           | 200，data=[]                                |
| TC-2.8-901 | 员工越权访问             | Authorization覆盖为 `{{employeeToken}}` | 403 权限不足                         |

**各测试用例 URL**

```
// TC-2.8-001 正常返回在职员工列表
GET {{baseUrl}}/api/employee/list

// TC-2.8-901 员工越权访问（Authorization 覆盖为 {{employeeToken}}）
GET {{baseUrl}}/api/employee/list
```

**业务规则**

1. 固定只返回 `status=ACTIVE` 的员工，停用员工不出现在结果中
2. 返回结果按 `id DESC` 排序
3. 无筛选参数，响应始终为完整在职列表

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 打开报名弹窗/选人组件、课程分配场景初始化时                  |
| **请求构造** | 无参数，直接 GET 即可                                        |
| **响应处理** | 成功：填充下拉选项；失败：展示空态并提示 `msg`               |
| **注意事项** | 本接口不分页，数据量极大时考虑结合关键字搜索；请勿将此接口用于员工管理列表展示（应使用 2.1 分页接口） |

**接口备注与改进建议**

- **已知限制**：不支持按关键字过滤，无法用于实时搜索场景
- **潜在改进**：添加可选的 `name/department` 过滤参数，支持远程搜索下拉
- **前后端约定**：返回数组，不是分页对象；前端直接按数组处理

---
## 三、课程管理模块 (CourseController)

**Controller文件**: `com.example.controller.CourseController`  
**模块说明**: 管理培训课程信息、选课退课、成绩录入等功能  
**权限说明**:

- 📖 课程查询（3.2/3.3）：ALL，所有角色均可访问
- 📖 全量课程列表（3.13）：ALL，所有角色均可访问（用于下拉选择器）
- 🔐 课程增删改及管理查询（3.1/3.4/3.5/3.9）：ADMIN + SUPER_ADMIN
- 🔐 管理员代为操作选课/退课（3.10/3.11）：ADMIN + SUPER_ADMIN
- 🔐 成绩录入（3.12）：ADMIN + SUPER_ADMIN
- 👤 选课/退课/查询我的选课（3.6/3.7/3.8）：EMPLOYEE（管理员无权调用）
- ⚙️ 课程自动停用（3.14）：系统定时任务，无需手动调用

**⚠️ 已知设计局限（记录在案，暂不修改）**

1. `enroll`、`drop`、`admin-enroll`、`admin-drop`、`record-grade` 五个接口均以 `Map<String, Object>` 接收请求体，无法使用注解式 `@Valid` 参数校验，字段验证完全依赖手动判断
2. `sortBy` 参数直接透传至 MyBatis `<choose>` 白名单，非法值会静默降级为默认排序（`ORDER BY id DESC`），不返回错误提示
3. 管理员退课（3.11）和管理员报名（3.10）使用 `POST` 方法（RPC 风格），与 REST 语义不完全一致；与全项目风格保持一致，暂不修改

---

### 3.1 添加课程 🔐

**功能描述**: 管理员添加新培训课程，课程编号须全局唯一，添加成功后初始 `enrolled=0`、`status=ACTIVE`。

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/course/add`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求 Body 参数 (raw JSON)**

| 参数名      | 类型    | 是否必填 | 说明                               |
| ----------- | ------- | -------- | ---------------------------------- |
| name        | String  | 是       | 课程名称                           |
| no          | String  | 是       | 课程编号，全局唯一                 |
| description | String  | 否       | 课程描述                           |
| times       | String  | 否       | 总课时                             |
| teacher     | String  | 否       | 授课教师                           |
| location    | String  | 否       | 培训地点                           |
| startDate   | String  | 否       | 开始日期，格式 `yyyy-MM-dd`        |
| endDate     | String  | 否       | 结束日期，格式 `yyyy-MM-dd`        |
| capacity    | Integer | 否       | 最大容量，默认 30                  |
| status      | String  | 否       | `ACTIVE` / `INACTIVE`，默认 ACTIVE |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": 13
}
```

> 💡 **`data` 字段**：返回新创建课程的 ID（整数），前端可据此跳转课程详情页或后续带入操作。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景     | Body 关键字段                   | 预期结果                |
| ---------- | ------------ | ------------------------------- | ----------------------- |
| TC-3.1-001 | 完整信息添加 | 所有字段（no=C006）             | 200，data 为新课程 ID（整数） |
| TC-3.1-002 | 最小必填项   | 仅 name + no（no=C007）         | 200，data 为新课程 ID（整数） |
| TC-3.1-201 | 课程编号重复 | no=C001（已存在）               | 500，课程编号已存在     |
| TC-3.1-202 | 课程名称为空 | name=""                         | 500，课程名称不能为空   |
| TC-3.1-203 | 课程编号为空 | no=""                           | 500，课程编号不能为空   |
| TC-3.1-204 | 课时格式非法 | times="abc"                     | 500，课时格式不正确     |
| TC-3.1-205 | 容量为零     | capacity=0                      | 500，课程容量必须大于 0 |
| TC-3.1-206 | 状态值非法   | status="OPEN"                   | 500，课程状态值不合法   |
| TC-3.1-207 | 日期格式非法 | startDate="2025/05/01"          | 500，开始日期格式不正确 |
| TC-3.1-901 | 员工越权访问 | Authorization={{employeeToken}} | 403 权限不足            |

**各测试用例 Body**

```json
// TC-3.1-001 完整信息添加
{
  "name": "Python数据分析",
  "no": "C006",
  "description": "使用Python进行数据分析和可视化",
  "times": "40",
  "teacher": "周老师",
  "location": "培训室C",
  "startDate": "2025-05-01",
  "endDate": "2025-05-15",
  "capacity": 30,
  "status": "ACTIVE"
}
```

```json
// TC-3.1-002 最小必填项
{
  "name": "简单测试课程",
  "no": "C007"
}
```

```json
// TC-3.1-201 课程编号重复（使用已存在编号 C001）
{
  "name": "重复编号测试",
  "no": "C001"
}
```

```json
// TC-3.1-202 课程名称为空
{
  "name": "",
  "no": "C008"
}
```

```json
// TC-3.1-203 课程编号为空
{
  "name": "空编号测试",
  "no": ""
}
```

```json
// TC-3.1-204 课时格式非法
{
  "name": "课时校验测试",
  "no": "C099",
  "times": "abc"
}
```

```json
// TC-3.1-205 容量为零
{
  "name": "容量校验测试",
  "no": "C099",
  "capacity": 0
}
```

```json
// TC-3.1-206 状态值非法
{
  "name": "状态校验测试",
  "no": "C099",
  "status": "OPEN"
}
```

```json
// TC-3.1-207 日期格式非法（斜杠分隔符）
{
  "name": "日期格式测试",
  "no": "C099",
  "startDate": "2025/05/01"
}
```

```json
// TC-3.1-901 权限：employee无权添加课程
// ⚠️ 将 Authorization 覆盖为 {{employeeToken}}，Body保持正常内容
{
  "name": "权限测试课程",
  "no": "C009"
}
```

**业务规则**

1. `name` 和 `no` 为必填项
2. `no`（课程编号）必须全局唯一，重复时返回错误
3. `enrolled` 由系统自动初始化为 0，前端无需传入
4. `status` 默认 `ACTIVE`；如传入则仅允许 `ACTIVE` / `INACTIVE`
5. `times`（课时）如传入则必须为非负整数字符串（如 `"40"`）
6. `capacity`（容量）如传入则必须大于 0
7. `startDate` / `endDate` 如传入则必须为 `yyyy-MM-dd` 格式

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 课程管理页面点击「新增课程」，提交表单时                     |
| **请求构造** | JSON body，必填 `name` + `no`；其余选填                      |
| **响应处理** | 成功：关闭对话框、刷新课程列表（调用 3.2）；失败：展示 `msg` |
| **注意事项** | `no` 全系统唯一，重复提交会报错；`enrolled` 无需传入         |

**接口备注与改进建议**

- **输入校验已全部在后端 Service 层实现**：`startDate`/`endDate` 使用 `LocalDate.parse()`；`times` 校验非负整数字符串；`capacity` 校验 > 0；`status` 校验枚举值（`ACTIVE`/`INACTIVE`）
- **删除限制**：已有员工选课的课程不可删除（见 3.5）

---

### 3.2 分页查询课程 📖

**功能描述**: 分页查询课程列表，支持按课程名称、编号、教师、地点、课时、容量、状态进行筛选；可通过 `sortBy` 参数对 9 个字段分别指定升/降序排序（`字段名_asc` / `字段名_desc`）。

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/course/page`
- **权限**: 📖 ALL

**请求参数 (Query String)**

| 参数名   | 类型    | 是否必填 | 默认值 | 说明                                                         |
| -------- | ------- | -------- | ------ | ------------------------------------------------------------ |
| pageNum  | Integer | 否       | 1      | 页码，从 1 开始，最小值 1（传 0 或负数返回 400 错误）        |
| pageSize | Integer | 否       | 10     | 每页条数，范围 1–200（超出上限返回 400 错误）              |
| name     | String  | 否       | —      | 课程名称模糊查询                                             |
| no       | String  | 否       | —      | 课程编号模糊查询                                             |
| teacher  | String  | 否       | —      | 授课教师模糊查询                                             |
| location | String  | 否       | —      | 培训地点模糊查询                                             |
| times    | String  | 否       | —      | 课时精确匹配（如 `40`）                                      |
| capacity | Integer | 否       | —      | 容量精确匹配（如 `30`）                                      |
| status   | String  | 否       | —      | 状态精确匹配：`ACTIVE` / `INACTIVE`                          |
| sortBy   | String  | 否       | —      | 排序字段: id, name, no, teacher, times, location, capacity, startDate, endDate, enrolled, status |
| sortOrder| String  | 否       | desc   | 排序方向: asc / desc                                        |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "pageNum": 1,
    "pageSize": 10,
    "total": 5,
    "pages": 1,
    "list": [
      {
        "id": 1,
        "name": "银行业务基础培训",
        "no": "C001",
        "description": "面向新员工的银行业务基础知识培训",
        "times": "40",
        "teacher": "陈老师",
        "location": "总部培训室A",
        "startDate": "2024-01-10",
        "endDate": "2024-01-20",
        "capacity": 30,
        "enrolled": 2,
        "status": "ACTIVE"
      }
    ]
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景               | URL 关键参数                   | 预期结果                              |
| ---------- | ---------------------- | ------------------------------ | ------------------------------------- |
| TC-3.2-001 | 基础分页               | `pageNum=1&pageSize=10`        | 200，返回分页对象，字段完整           |
| TC-3.2-002 | 按名称模糊查询         | `name=风险`                    | 200，list 中课程名称均命中            |
| TC-3.2-003 | 按教师查询             | `teacher=陈老师`               | 200，返回陈老师的课程                 |
| TC-3.2-004 | 按状态查询             | `status=ACTIVE`                | 200，list 中状态均为 ACTIVE           |
| TC-3.2-005 | 组合查询               | `teacher=陈老师&status=ACTIVE` | 200，AND 条件同时生效                 |
| TC-3.2-006 | 按课时精确筛选         | `times=40`                     | 200，list 中课时均为 40               |
| TC-3.2-007 | 按容量精确筛选         | `capacity=30`                  | 200，list 中容量均为 30               |
| TC-3.2-008 | 按报名人数降序         | `sortBy=enrolled_desc`         | 200，enrolled 字段从大到小            |
| TC-3.2-009 | 按达名人数升序         | `sortBy=enrolled_asc`          | 200，enrolled 字段从小到大            |
| TC-3.2-010 | 按开课日期升序         | `sortBy=startDate_asc`         | 200，startDate 从早到晚               |
| TC-3.2-011 | 按开课日期降序         | `sortBy=startDate_desc`        | 200，startDate 从晚到早               |
| TC-3.2-012 | 按课时降序（数字排序） | `sortBy=times_desc`            | 200，times 按数字大小降序，不是字母序 |
| TC-3.2-013 | 按容量升序             | `sortBy=capacity_asc`          | 200，capacity 从小到大                |
| TC-3.2-014 | 按课程名称升序         | `sortBy=name_asc`              | 200，name 按拼音/字母升序             |
| TC-3.2-015 | 传无效 sortBy 默认除序 | `sortBy=invalid`               | 200，列表按 id DESC 返回              |
| TC-3.2-101 | 超大页码               | `pageNum=999&pageSize=10`      | 200，`list=[]`，`total/pages` 正常    |
| TC-3.2-201 | pageNum=0（非法）        | `pageNum=0&pageSize=10`        | 400，渠上 “pageNum必须大于等于1”        |
| TC-3.2-202 | pageSize超出200           | `pageNum=1&pageSize=201`       | 400，渠上 “pageSize不能超过200”         |

**各测试用例 URL**

```
// TC-3.2-001 基础分页
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10

// TC-3.2-002 按名称模糊查询
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&name=风险

// TC-3.2-003 按教师查询
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&teacher=陈老师

// TC-3.2-004 按状态查询
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&status=ACTIVE

// TC-3.2-005 组合查询
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&teacher=陈老师&status=ACTIVE

// TC-3.2-006 按课时精确筛选
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&times=40

// TC-3.2-007 按容量精确筛选
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&capacity=30

// TC-3.2-008 按报名人数降序
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&sortBy=enrolled_desc

// TC-3.2-009 按报名人数升序
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&sortBy=enrolled_asc

// TC-3.2-010 按开课日期升序
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&sortBy=startDate_asc

// TC-3.2-011 按开课日期降序
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&sortBy=startDate_desc

// TC-3.2-012 按课时降序（数字排序，非字母序）
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&sortBy=times_desc

// TC-3.2-013 按容量升序
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&sortBy=capacity_asc

// TC-3.2-014 按课程名称升序
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&sortBy=name_asc

// TC-3.2-015 传无效 sortBy 应回退默认排序
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=10&sortBy=invalid

// TC-3.2-101 超大页码
GET {{baseUrl}}/api/course/page?pageNum=999&pageSize=10

// TC-3.2-201 pageNum=0非法
GET {{baseUrl}}/api/course/page?pageNum=0&pageSize=10

// TC-3.2-202 pageSize超出200
GET {{baseUrl}}/api/course/page?pageNum=1&pageSize=201
```

**业务规则**

1. 所有筛选条件均可选，不传则不过滤
2. `name`/`no`/`teacher`/`location` 使用 LIKE 模糊匹配；`times`/`capacity` 为精确匹配；`status` 为精确匹配
3. `sortBy` 格式为 `字段名_asc`（升序）/ `字段名_desc`（降序）；支持字段：`name` / `no` / `times` / `teacher` / `location` / `startDate` / `endDate` / `capacity` / `enrolled`；不传或传无效值时按 `id DESC`。特别说明：`times` 字段为字符串存储，内部使用 `CAST(times AS UNSIGNED)` 进行数字排序，而非字母序
4. `enrolled` 字段反映当前有效报名人数（含 ENROLLED + COMPLETED，不含 DROPPED）

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 课程管理/选课页面初始化、筛选条件变更、翻页时                |
| **请求构造** | `pageNum/pageSize` + 各筛选参数组成 Query String；空值不传   |
| **响应处理** | 成功：渲染表格和分页组件；失败：展示 `msg`                   |
| **注意事项** | `sortBy` 格式为 `字段名_asc` / `字段名_desc`，9 个字段均支持升/降序；旧版 `/hot-courses` 已删除 |

**接口备注与改进建议**

- **排序实现**：`sortBy` 现支持 9 个字段 × 升/降序，共9 个白名单 `<when>` 分支初始化在 CourseMapper.xml 的 `<choose>` 块中，不使用字符串拼接 SQL，无注入风险；`times` 字段经 `CAST(times AS UNSIGNED)` 处理保证数字排序正确

---

### 3.3 根据ID查询课程详情📖

**功能描述**: 根据课程ID查询详细信息

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/course/{id}`
- **权限**: 📖 ALL

**请求参数 (Path Variable)**

| Key  | Value示例 | Description                       |
| ---- | --------- | --------------------------------- |
| id   | 1         | 课程ID，直接写在URL路径中（必填） |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "id": 1,
    "name": "银行业务基础培训",
    "no": "C001",
    "description": "面向新员工的银行业务基础知识培训，包括存款、贷款、支付结算等基本业务",
    "times": "40",
    "teacher": "陈老师",
    "location": "总部培训室A",
    "startDate": "2024-01-10",
    "endDate": "2024-01-20",
    "capacity": 30,
    "enrolled": 2,
    "status": "ACTIVE"
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景         | URL             | 预期结果                            |
| ---------- | ---------------- | --------------- | ----------------------------------- |
| TC-3.3-001 | 查询存在的课程   | /api/course/1   | 200，返回课程详细信息，data不为null |
| TC-3.3-201 | 查询不存在的课程 | /api/course/999 | 500，课程不存在   |

**各测试用例 URL**

```
// TC-3.3-001 查询存在的课程
GET {{baseUrl}}/api/course/1
```

```
// TC-3.3-201 查询不存在的课程
GET {{baseUrl}}/api/course/999
```

**业务规则**

1. id 直接写在路径中，不是查询参数
2. 课程不存在时抛出异常，返回 code=500、msg="课程不存在"
3. enrolled 字段反映当前实际报名人数

**前端集成说明**

| 场景         | 建议                                             |
| ------------ | ------------------------------------------------ |
| 课程详情页   | 路由携带 courseId，进入页面时调用此接口填充表单  |
| 编辑前预加载 | 在更新（3.4）前调用，获取当前值作为默认填充      |
| 错误处理     | data 为 null 时跳转 404 页面或提示"课程已不存在" |

**接口备注与改进建议**

- 此接口为公开查询接口，无需区分角色，前端可直接缓存结果（短时间内重复查询同一ID无需重新请求）
- enrolled 字段实时反映选课人数，如需展示容量比例可计算 `enrolled / capacity`

---

### 3.4 更新课程信息 🔐

**功能描述**: 管理员更新课程信息

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/course/update`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求Body参数 (raw JSON)**

| Key         | Value示例              | Description                  |
| ----------- | ---------------------- | ---------------------------- |
| id          | 1                      | 课程ID，用于定位记录（必填） |
| name        | 银行业务基础培训(更新) | 课程名称（可选）             |
| description | 更新后的描述           | 课程描述（可选）             |
| times       | 45                     | 课时（可选）                 |
| teacher     | 李老师                 | 授课教师（可选）             |
| location    | 培训室B                | 培训地点（可选）             |
| startDate   | 2025-02-01             | 开始日期（可选）             |
| endDate     | 2025-02-10             | 结束日期（可选）             |
| capacity    | 35                     | 最大容量（可选）             |
| status      | ACTIVE                 | 状态（可选）                 |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": "更新课程成功"
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景           | Body关键字段                    | 预期结果                        |
| ---------- | ------------------ | ------------------------------- | ------------------------------- |
| TC-3.4-001 | 更新多个字段       | id=1，含name/teacher/capacity等 | 200，更新成功                   |
| TC-3.4-002 | 只更新单个字段     | id=2，只含teacher               | 200，更新成功                   |
| TC-3.4-201 | ID不存在           | id=999                          | 500，课程不存在                 |
| TC-3.4-202 | ID为空             | 不传id字段                      | 500，ID不能为空                 |
| TC-3.4-203 | 容量小于已报名人数 | id=1，capacity=1                | 500，容量不能小于当前已报名人数 |
| TC-3.4-204 | 状态值非法         | id=1，status="CLOSED"           | 500，课程状态值不合法           |
| TC-3.4-205 | 课时格式非法       | id=1，times="-1"                | 500，课时不能为负数             |
| TC-3.4-901 | 权限：employee越权 | id=1（用employeeToken）         | 403，权限不足                   |

**各测试用例 Body**

```json
// TC-3.4-001 更新多个字段
{
  "id": 1,
  "name": "银行业务基础培训（2025版）",
  "description": "更新后的课程描述",
  "teacher": "陈老师、李老师",
  "capacity": 35
}
```

```json
// TC-3.4-002 只更新单个字段
{
  "id": 2,
  "teacher": "王老师"
}
```

```json
// TC-3.4-201 ID不存在
{
  "id": 999,
  "teacher": "王老师"
}
```

```json
// TC-3.4-202 不传id字段
{
  "name": "测试课程名称更新",
  "teacher": "王老师"
}
```

```json
// TC-3.4-203 容量小于当前已报名人数（需确保 id=1 的课程 enrolled>0）
{
  "id": 1,
  "capacity": 1
}
```

```json
// TC-3.4-204 状态值非法
{
  "id": 1,
  "status": "CLOSED"
}
```

```json
// TC-3.4-205 课时为负数
{
  "id": 1,
  "times": "-1"
}
```

```json
// TC-3.4-901 权限：employee无权更新课程
// ⚠️ 将 Authorization 覆盖为 {{employeeToken}}，Body保持正常内容
{
  "id": 1,
  "teacher": "权限测试"
}
```

**业务规则**

1. id 字段必填，其余字段均可选
2. no（课程编号）不可通过此接口修改
3. enrolled（已报名人数）不可手动修改，由系统自动维护

**前端集成说明**

| 场景             | 建议                                                       |
| ---------------- | ---------------------------------------------------------- |
| 课程编辑表单提交 | 先调用 3.3 获取原始数据填充表单，提交时只发送变更字段 + id |
| 状态切换         | 仅传 `{"id": X, "status": "INACTIVE"}` 即可禁用课程        |
| 错误提示         | id不存在时后端返回500，前端统一拦截 code=500 给出友好提示  |

**接口备注与改进建议**

- `no`（课程编号）不可通过此接口修改
- `capacity` 不得小于当前 `enrolled` 值，后端已校验，违反时返回具体的已报名人数提示
- `status` 仅允许 `ACTIVE` / `INACTIVE`；`times` 仅允许非负整数字符串；所有校验均在 Service 层完成

---

### 3.5 删除课程 🔐

**功能描述**: 管理员删除课程，支持单条和批量。单条删除是 `ids=[id]` 的特例，与员工模块保持一致。物理删除，操作不可逆。

**接口信息**

- **请求方法**: `DELETE`
- **请求路径**: `{{baseUrl}}/api/course/batch`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求Body参数 (raw JSON)**

| 参数名 | 类型           | 是否必填 | 说明                                                |
| ------ | -------------- | -------- | --------------------------------------------------- |
| ids    | Array<Integer> | 是       | 要删除的课程 ID 数组；单条删除传 `[id]`，批量传多个 |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": "删除成功"
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                         | Body                        | 预期结果                    |
| ---------- | -------------------------------- | --------------------------- | --------------------------- |
| TC-3.5-001 | 单条删除（无ENROLLED记录）       | ids=[12]                    | 200，删除成功               |
| TC-3.5-002 | 批量删除多条（无ENROLLED记录）   | ids=[12, 13]                | 200，全部删除成功           |
| TC-3.5-201 | 包含不存在的ID                   | ids=[999]                   | 错误，课程不存在            |
| TC-3.5-202 | 包含有ENROLLED学员的课程         | ids=[6]                     | 错误，提示X名员工正在报名中 |
| TC-3.5-203 | ids 为空数组                     | ids=[]                      | 错误，ID列表不能为空        |
| TC-3.5-901 | 权限：employee越权               | ids=[12]（用employeeToken） | 403，权限不足               |

**各测试用例 Body**

```json
// TC-3.5-001 单条删除（C012，INACTIVE且无ENROLLED记录）
{
  "ids": [12]
}
```

```json
// TC-3.5-002 批量删除（需确保 id=12、13 无 ENROLLED 选课记录）
{
  "ids": [12, 13]
}
```

```json
// TC-3.5-201 包含不存在的ID
{
  "ids": [999]
}
```

```json
// TC-3.5-202 包含有ENROLLED学员的课程（C006 有员工在报名中）
{
  "ids": [6]
}
```

```json
// TC-3.5-203 空数组
{
  "ids": []
}
```

```json
// TC-3.5-901 权限：employee越权
// ⚠️ 将 Authorization 覆盖为 {{employeeToken}}
{
  "ids": [12]
}
```

**业务规则**

1. 物理删除，无法恢复
2. 建议先用 3.4 将课程状态改为 INACTIVE（禁用）而非直接删除
3. **删除拦截**：任一课程存在状态为 `ENROLLED` 的选课记录，整批拒绝并回滚，提示具体课程名和人数；`DROPPED` 和 `COMPLETED` 记录不影响删除
4. 任一 ID 不存在，整批报错回滚
5. 删除课程后，该课程的 `DROPPED`/`COMPLETED` 历史选课记录仍保留在 employee_course 表中（course_id 变为悬空引用），但因课程名称和编号已冗余存储，历史记录可单独展示
6. employee_course 表的 course_id 为普通索引，无外键约束，数据库层不做级联保护，拦截完全由应用层负责

**前端集成说明**

| 场景         | 建议                                                                                     |
| ------------ | ---------------------------------------------------------------------------------------- |
| 单条删除按钮 | 传 `{"ids": [courseId]}`，弹出确认对话框后调用                                           |
| 批量删除按钮 | 收集勾选的课程 ID 数组，传 `{"ids": [id1, id2, ...]}`                                    |
| 软删除优先   | 推荐先调用 3.4 将状态改为 INACTIVE，而非直接删除                                         |
| 错误处理     | 后端返回「还有 X 名员工正在报名中」时，前端展示具体人数，引导管理员先处理 ENROLLED 记录 |

**接口备注与改进建议**

- 当前为物理删除，生产环境建议改为逻辑删除（添加 `deleted` 字段）
- Service 层先逐条校验所有 ID，全部通过后执行单次批量 DELETE，整体包裹在同一事务中，任一失败全部回滚

---

### 3.6 员工选课 👤

**功能描述**: 员工选择培训课程，选课后课程 enrolled 自动 +1

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/course/enroll`
- **Content-Type**: `application/json`
- **权限**: 👤 EMPLOYEE

**请求Body参数 (raw JSON)**

| Key      | Value示例 | Description    |
| -------- | --------- | -------------- |
| courseId | 1         | 课程ID（必填） |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "选课成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景             | Body关键字段                                    | 预期结果                     |
| ---------- | -------------------- | ----------------------------------------------- | ---------------------------- |
| TC-3.6-001 | 正常选课             | courseId=4                                      | 200，选课成功                |
| TC-3.6-002 | 退课后重新选课       | courseId=5（DB中预置DROPPED）                   | 200，选课成功                |
| TC-3.6-201 | 重复选课             | courseId=1（employeeToken员工已选）             | 错误，已选过此课程           |
| TC-3.6-202 | 课程不存在           | courseId=999                                    | 错误，课程不存在             |
| TC-3.6-203 | 选课（INACTIVE课程） | courseId=11（C011，跨境支付与外汇业务，已停用） | 错误，该课程已停用，无法报名 |
| TC-3.6-204 | 课程名额已满         | courseId=9（C009，名额已满）                 | 错误，该课程名额已满         |
| TC-3.6-901 | 权限：admin越权      | courseId=4（用adminToken）                      | 403，权限不足                |

**各测试用例 Body**

```json
// TC-3.6-001 正常选课（主请求使用 employeeToken，employeeId 自动从 JWT 读取）
{
  "courseId": 4
}
```

```json
// TC-3.6-002 退课后重新选课（需使用对课程5 有 DROPPED 记录的员工 Token）
{
  "courseId": 5
}
```

```json
// TC-3.6-201 重复选课（需使用已对该课程 ENROLLED 的员工 Token）
{
  "courseId": 1
}
```

```json
// TC-3.6-202 课程不存在
{
  "courseId": 999
}
```

```json
// TC-3.6-203 INACTIVE课程（已停用，无法报名）
{
  "courseId": 11
}
```

```json
// TC-3.6-204 课程名额已满（C009 enrolled=capacity）
{
  "courseId": 9
}
```

```json
// TC-3.6-901 权限测试（⚠️ 将 Authorization 覆盖为 {{adminToken}}）
{
  "courseId": 4
}
```

**业务规则**

1. 员工不能重复选择同一课程（状态为 ENROLLED 或 COMPLETED 时均视为已选）
2. 状态为 DROPPED（已退课）的员工可以重新选择该课程
3. 课程已报名人数达到 capacity 时不能再选
4. 选课成功后，课程的 enrolled 字段自动 +1
5. 选课记录状态默认为 ENROLLED

**前端集成说明**

| 场景     | 建议                                                     |
| -------- | -------------------------------------------------------- |
| 选课按钮 | 点击后调用此接口，成功后刷新课程详情（enrolled +1）      |
| 重复选课 | 后端返回 code=500，前端提示"您已报名此课程"              |
| 满员处理 | 调用前可先用 3.3 检查 enrolled >= capacity，提前灰化按钮 |

**接口备注与改进建议**

- 课程状态检查已实现：INACTIVE 状态的课程不允许选课（课程表只有 ACTIVE/INACTIVE 两种状态，不存在课程级别的 COMPLETED 状态）

---

### 3.7 员工退课 👤

**功能描述**: 员工退出已选课程，退课后课程 enrolled 自动 -1

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/course/drop`
- **Content-Type**: `application/json`
- **权限**: 👤 EMPLOYEE

**请求Body参数 (raw JSON)**

| Key      | Value示例 | Description    |
| -------- | --------- | -------------- |
| courseId | 1         | 课程ID（必填） |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "退课成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景               | Body关键字段                                            | 预期结果                                   |
| ---------- | ---------------------- | ------------------------------------------------------- | ------------------------------------------ |
| TC-3.7-001 | 正常退课               | courseId=6（C006，开课日期2026-04-10，先用3.6选课）     | 200，退课成功                              |
| TC-3.7-201 | 未选此课程（从未选过） | courseId=999                                            | 错误，未找到选课记录                       |
| TC-3.7-202 | 已完成的课程           | courseId=1（E001该课程COMPLETED）                       | 错误，已完成的课程不能退课                 |
| TC-3.7-203 | 已退课的课程重复退课   | courseId=6                                              | 错误，未找到选课记录                       |
| TC-3.7-204 | 课程已开始后退课       | courseId=4（C004，开课日期2026-03-10已过，先用3.6报名） | 错误，课程已于 2026-03-10 开始，不允许退课 |
| TC-3.7-901 | 权限：admin越权        | courseId=6（用adminToken）                              | 403，权限不足                              |

**各测试用例 Body**

```json
// TC-3.7-001 正常退课（C006开课日期2026-04-10未到，E001初始已ENROLLED，可直接运行）
{
  "courseId": 6
}
```

```json
// TC-3.7-201 未选此课程（从未选过）
{
  "courseId": 999
}
```

```json
// TC-3.7-202 已完成的课程（E001对C001为COMPLETED状态）
{
  "courseId": 1
}
```

```json
// TC-3.7-203 已退课的课程重复退课（E001对C006预置DROPPED）
{
  "courseId": 6
}
```

```json
// TC-3.7-204 课程已开始后退课（C004开课日期2026-03-10已过，先用TC-3.6-001报名C004再运行本用例）
{
  "courseId": 4
}
```

```json
// TC-3.7-901 权限测试（⚠️ 将 Authorization 覆盖为 {{adminToken}}）
{
  "courseId": 6
}
```

**业务规则**

1. 只能退出状态为 ENROLLED 的课程
2. 已完成（COMPLETED）的课程不能退课
3. 已退课（DROPPED）的课程不能再次退课（系统不再显示该记录）
4. **课程已开始后不允许退课**：若当前日期晚于课程 `startDate`，接口返回"课程已于 YYYY-MM-DD 开始，不允许退课"
5. 退课成功后，课程的 enrolled 字段自动 -1
6. 选课记录软删除：状态更新为 DROPPED，保留历史记录

**前端集成说明**

| 场景     | 建议                                                         |
| -------- | ------------------------------------------------------------ |
| 退课按钮 | 仅在选课状态为 ENROLLED 且课程 `startDate` 未到时显示，COMPLETED 或已开始时隐藏 |
| 退课成功 | 刷新我的选课列表（3.8）和课程详情中的 enrolled 人数          |
| 错误提示 | code=500 时展示后端返回的 msg，涵盖"已完成""已开始""未找到记录"等场景 |

**接口备注与改进建议**

- 退课为软删除（状态改为 DROPPED），历史记录保留，符合审计要求
- 退课截止时间限制已实现：课程 `startDate` 当天之后不允许退课，前端可在课程列表中提前隐藏退课按钮

---

### 3.8 分页查询我的选课记录 👤

**功能描述**: 员工分页查询自己的选课记录，从 JWT Token 中自动识别身份，无需传入 employeeId

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/course/enrollments`
- **权限**: 👤 EMPLOYEE

**请求参数 (Params)**

| Key      | Value示例   | Description                              |
| -------- | ----------- | ---------------------------------------- |
| pageNum  | 1           | 页码，从 1 开始，最小値 1（传 0 或负数返回 400 错误） |
| pageSize | 10          | 每页条数，范围 1–200（超出上限返回 400 错误）     |
| status   | ENROLLED    | 选课状态筛选（可选）：ENROLLED / COMPLETED / DROPPED，不传则返回所有状态 |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "total": 5,
    "list": [
      {
        "id": 1,
        "employeeId": 1,
        "courseId": 1,
        "name": "银行业务基础培训",
        "no": "C001",
        "enrollTime": "2026-03-20T12:32:55.000+00:00",
        "status": "COMPLETED",
        "score": 88.50,
        "employeeName": null,
        "createTime": "2026-03-20T12:32:55.000+00:00",
        "updateTime": "2026-03-20T12:32:55.000+00:00"
      }
    ],
    "total": 5,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  }
}
```

> 💡 **关于 `employeeName`**：3.8 是“查询我自己的选课记录”，前端通常不需要员工姓名；当前响应里该字段来自通用实体，但本接口未补员工表关联值，因此通常为 `null`，前端可直接忽略。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景        | Params参数                              | 预期结果                          |
| ---------- | --------------- | --------------------------------------- | --------------------------------- |
| TC-3.8-001 | 基础分页查询    | `pageNum=1&pageSize=10`                 | 200，返回当前员工选课记录分页对象 |
| TC-3.8-002 | 调整每页条数    | `pageNum=1&pageSize=3`                  | 200，list 条数 ≤ 3                |
| TC-3.8-003 | 按状态筛选（进行中） | `pageNum=1&pageSize=10&status=ENROLLED` | 200，仅返回 status=ENROLLED 的记录 |
| TC-3.8-004 | 按状态筛选（已完成） | `pageNum=1&pageSize=10&status=COMPLETED` | 200，仅返回 status=COMPLETED 的记录 |
| TC-3.8-101 | 超大页码        | `pageNum=999&pageSize=10`               | 200，list 为空数组，total 不变    |
| TC-3.8-201 | pageNum=0（非法） | `pageNum=0&pageSize=10`                 | 400，提示 “pageNum必须大于等于1”       |
| TC-3.8-202 | pageSize超出200  | `pageNum=1&pageSize=201`                | 400，提示 “pageSize不能超过200”        |
| TC-3.8-901 | 权限：admin越权 | `pageNum=1&pageSize=10`（用adminToken） | 403，权限不足                     |

**各测试用例 URL**

```
// TC-3.8-001 基础分页
GET {{baseUrl}}/api/course/enrollments?pageNum=1&pageSize=10

// TC-3.8-002 每页3条
GET {{baseUrl}}/api/course/enrollments?pageNum=1&pageSize=3

// TC-3.8-003 按状态筛选（进行中）
GET {{baseUrl}}/api/course/enrollments?pageNum=1&pageSize=10&status=ENROLLED

// TC-3.8-004 按状态筛选（已完成）
GET {{baseUrl}}/api/course/enrollments?pageNum=1&pageSize=10&status=COMPLETED

// TC-3.8-101 超大页码
GET {{baseUrl}}/api/course/enrollments?pageNum=999&pageSize=10

// TC-3.8-201 pageNum=0非法
GET {{baseUrl}}/api/course/enrollments?pageNum=0&pageSize=10

// TC-3.8-202 pageSize超出200
GET {{baseUrl}}/api/course/enrollments?pageNum=1&pageSize=201

// TC-3.8-901 权限：admin越权
GET {{baseUrl}}/api/course/enrollments?pageNum=1&pageSize=10
```

**业务规则**

1. 接口自动从 Token 中识别当前登录员工，**无需也不接受** employeeId 参数
2. 不传 `status` 时返回该员工的所有选课记录（包括 ENROLLED、COMPLETED、DROPPED）
3. 传 `status` 参数可筛选特定状态的记录，如 `status=ENROLLED` 仅返回进行中的课程
4. score 字段：未录入成绩时为 null
5. 按选课时间倒序排列
6. 管理员查看任意员工的选课记录请使用分页接口 3.9

**前端集成说明**

| 场景       | 建议                                                   |
| ---------- | ------------------------------------------------------ |
| 我的课程页 | 登录后进入"我的课程"调用，pageSize 建议 10             |
| 状态筛选   | 传入 `status` 参数实现服务端筛选（ENROLLED / COMPLETED / DROPPED），不同 Tab 传不同 status 值 |
| 成绩展示   | score 为 null 时显示"待录入"                           |
| 翻页       | 使用 `total` 和 `pages` 字段控制分页组件               |

**接口备注与改进建议**

- 管理员若需查看指定员工记录，请使用 3.9（分页查询选课记录，支持 employeeId 过滤）

---

### 3.9 分页查询选课记录 🔐 

**功能描述**: 管理员分页查询选课记录，支持按员工ID、课程ID、状态、员工姓名、课程名称筛选，以及自定义排序

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/course/enrollments/page`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求参数 (Params)**

| Key          | Value示例 | Description                              |
| ------------ | --------- | ---------------------------------------- |
| pageNum      | 1         | 页码，从 1 开始，最小値 1（传 0 或负数返回 400 错误） |
| pageSize     | 10        | 每页条数，范围 1–200（超出上限返回 400 错误）     |
| employeeId   | 1         | 员工ID，筛选该员工的选课（可选）             |
| courseId     | 1         | 课程ID，筛选该课程的选课人（可选）           |
| status       |ENROLLED   | 状态筛选: ENROLLED/COMPLETED/DROPPED（可选）|
| employeeName | 李        | 员工姓名模糊搜索（可选）                   |
| name         | 银行      | 课程名称模糊搜索（可选）                   |
| sortBy       |enrollTime | 排序字段: id, employeeName, name, status, score, enrollTime |
| sortOrder    | desc      | 排序方向: asc / desc                      |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "total": 26,
    "list": [
      {
        "id": 17,
        "employeeId": 6,
        "courseId": 1,
        "name": "银行业务基础培训",
        "no": "C001",
        "enrollTime": "2026-03-20T12:32:55.000+00:00",
        "status": "COMPLETED",
        "score": 82.00,
        "employeeName": "孙丽",
        "createTime": "2026-03-20T12:32:55.000+00:00",
        "updateTime": "2026-03-20T12:32:55.000+00:00"
      }
    ],
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  }
}
```

> 💡 **字段说明**：文档中的旧版 `courseName`、`teacher`、`location`、`department` 并不是当前接口实际响应字段；如果前端需要这些信息，后端应改为专门的 DTO/VO 返回结构，而不是继续沿用 `EmployeeCourse` 实体。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景              | Params参数                                    | 预期结果                     |
| ---------- | --------------------- | --------------------------------------------- | ---------------------------- |
| TC-3.9-001 | 查询所有选课记录      | pageNum=1&pageSize=10                         | 返回全部选课记录分页         |
| TC-3.9-002 | 按员工ID筛选          | pageNum=1&pageSize=10&employeeId=1            | 返回员工1的所有选课          |
| TC-3.9-003 | 按课程ID筛选          | pageNum=1&pageSize=10&courseId=1              | 返回课程1的所有选课人        |
| TC-3.9-004 | 同时传两个条件（AND） | pageNum=1&pageSize=10&employeeId=1&courseId=1 | 返回员工1对课程1的选课记录   |
| TC-3.9-101 | 大页码（超出范围）    | pageNum=999&pageSize=10                       | 200，list为空数组，total不变 |
| TC-3.9-201 | pageNum=0（非法）     | pageNum=0&pageSize=10                         | 400，提示"pageNum必须大于等于1"    |
| TC-3.9-202 | pageSize超出200       | pageNum=1&pageSize=201                        | 400，提示"pageSize不能超过200"     |
| TC-3.9-901 | 权限：employee越权    | pageNum=1&pageSize=10（用employeeToken）      | 403，权限不足                |

**各测试用例 URL**

```
// TC-3.9-001 查询所有选课记录
GET {{baseUrl}}/api/course/enrollments/page?pageNum=1&pageSize=10

// TC-3.9-002 按员工ID筛选
GET {{baseUrl}}/api/course/enrollments/page?pageNum=1&pageSize=10&employeeId=1

// TC-3.9-003 按课程ID筛选
GET {{baseUrl}}/api/course/enrollments/page?pageNum=1&pageSize=10&courseId=1

// TC-3.9-004 AND条件：员工1 且 课程1
GET {{baseUrl}}/api/course/enrollments/page?pageNum=1&pageSize=10&employeeId=1&courseId=1

// TC-3.9-101 大页码
GET {{baseUrl}}/api/course/enrollments/page?pageNum=999&pageSize=10

// TC-3.9-201 pageNum=0非法
GET {{baseUrl}}/api/course/enrollments/page?pageNum=0&pageSize=10

// TC-3.9-202 pageSize超出200
GET {{baseUrl}}/api/course/enrollments/page?pageNum=1&pageSize=201

// TC-3.9-901 权限：employee无权查询
GET {{baseUrl}}/api/course/enrollments/page?pageNum=1&pageSize=10
```

**业务规则**

1. employeeId 和 courseId 均不传：返回所有选课记录（全量分页）
2. 只传 employeeId：查询该员工选了哪些课程
3. 只传 courseId：查询该课程有哪些员工选课
4. **两者同时传：AND 过滤**，返回该员工对该课程的选课记录（旧版"employeeId优先"逻辑已修正）
5. 返回结果按选课时间倒序、id倒序排列

**前端集成说明**

| 场景               | 建议                                                       |
| ------------------ | ---------------------------------------------------------- |
| 管理员查看全部选课 | 不传任何过滤参数，分页查询                                 |
| 按员工查看         | 员工详情页传 employeeId，查看该员工所有选课                |
| 按课程查看         | 课程详情页传 courseId，查看该课程所有选课人                |
| 联合筛选           | 同时传 employeeId + courseId，确认某员工对某课程的选课状态 |

**接口备注与改进建议**

- **已修正**：旧版本中 employeeId 和 courseId 同时传入时使用"employeeId 优先"的互斥逻辑，现已改为 AND 过滤，两个条件可同时生效
- 返回数据已通过 JOIN 补全 courseName/employeeName 等字段，前端无需额外请求
- 当前 `employeeId` / `courseId` 更适合作为前端内部联动参数：管理员通常先在员工管理页或课程列表页按 `username` / `name` / `no` / `courseName` 选中目标，再将对应 id 传入本接口
- 若需要让管理员直接在本接口完成搜索，建议后续扩展筛选参数：`employeeUsername`、`employeeName`、`courseNo`、`courseName`（其中 `employeeName` / `courseName` 建议支持模糊查询）

---

### 3.10 管理员为员工报名课程 🔐

**功能描述**: 管理员为指定员工报名指定课程。逻辑与员工自选课一致（3.6），但由管理员在 Body 中指定 employeeId；报名成功后系统向该员工发送通知。

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/course/admin-enroll`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求Body参数 (JSON)**

| 字段       | 类型    | 必填 | 说明           |
| ---------- | ------- | ---- | -------------- |
| employeeId | Integer | 是   | 要报名的员工ID |
| courseId   | Integer | 是   | 目标课程ID     |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": "选课成功"
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号    | 测试场景                                 | Body参数                                    | 预期结果                                 |
| ----------- | ---------------------------------------- | ------------------------------------------- | ---------------------------------------- |
| TC-3.10-001 | 正常报名                                 | employeeId=1, courseId=2                    | 200，选课成功，enrolled +1，员工收到通知 |
| TC-3.10-002 | 为已退课员工重新报名（DROPPED→ENROLLED） | employeeId=1 对已退课的课程                 | 200，复用历史记录，enrolled +1           |
| TC-3.10-201 | 员工已在选（ENROLLED/COMPLETED）状态     | employeeId=1, courseId=（已ENROLLED的课程） | 500，"您已选过该课程"                    |
| TC-3.10-202 | 课程名额已满                             | employeeId=X, courseId=（满员课程）         | 500，"该课程名额已满"                    |
| TC-3.10-203 | 课程已停用（INACTIVE）                   | employeeId=1, courseId=（INACTIVE课程）     | 500，"该课程已停用，无法报名"            |
| TC-3.10-204 | 员工ID不存在                             | employeeId=9999, courseId=1                 | 500，"员工不存在"                        |
| TC-3.10-205 | 课程ID不存在                             | employeeId=1, courseId=9999                 | 500，"课程不存在"                        |
| TC-3.10-901 | 权限：employee越权                       | employeeId=1, courseId=2（用employeeToken） | 403，权限不足                            |

**各测试用例 Body**

```json
// TC-3.10-001 正常报名
{
  "employeeId": 1,
  "courseId": 2
}
```

```json
// TC-3.10-002 为已退课员工重新报名（E001 对 C005 为 DROPPED）
{
  "employeeId": 1,
  "courseId": 5
}
```

```json
// TC-3.10-201 已选中的课程（用一条 status=ENROLLED 的 courseId）
{
  "employeeId": 1,
  "courseId": 1
}
```

```json
// TC-3.10-202 课程名额已满（C009）
{
  "employeeId": 1,
  "courseId": 9
}
```

```json
// TC-3.10-203 课程已停用（C011）
{
  "employeeId": 1,
  "courseId": 11
}
```

```json
// TC-3.10-204 员工不存在
{
  "employeeId": 9999,
  "courseId": 1
}
```

```json
// TC-3.10-205 课程不存在
{
  "employeeId": 1,
  "courseId": 9999
}
```

```json
// TC-3.10-901 权限：employee越权
// ⚠️ 将 Authorization 覆盖为 {{employeeToken}}，Body 保持正常内容
{
  "employeeId": 1,
  "courseId": 2
}
```

**业务规则**

1. 管理员不绕过 capacity 限制：课程满员时同样报名失败
2. 管理员不绕过 status 限制：INACTIVE 课程不允许报名
3. 员工对同一课程只能有一条有效记录（ENROLLED 或 COMPLETED），存在时报"已选过该课程"
4. 若该员工对该课程存在 DROPPED 历史记录，系统将复用该记录（DROPPED→ENROLLED），不新增行
5. 报名后系统向目标员工发送通知："管理员已为您报名课程：[课程名]"

**前端集成说明**

| 场景       | 建议                                                         |
| ---------- | ------------------------------------------------------------ |
| 员工详情页 | 展示员工已选课程列表，提供"为该员工报名课程"按钮，选择课程后调用此接口 |
| 课程详情页 | 展示已选员工列表，提供"添加员工"按钮，选择员工后调用此接口   |
| 批量报名   | 循环调用此接口（每次一个 employeeId+courseId 组合）          |

**接口备注与改进建议**

- 报名成功后前端应刷新课程 enrolled 字段（调用 3.3 或局部更新）
- 可通过 3.9 查询某员工/课程的选课状态，确认操作结果

---

### 3.11 管理员为员工退课 🔐

**功能描述**: 管理员将指定选课记录从 ENROLLED 改为 DROPPED，课程 enrolled 自动 -1。管理员操作不受课程开始日期限制，但不允许对 COMPLETED 状态的记录退课。

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/course/admin-drop`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求Body参数 (JSON)**

| 字段             | 类型    | 必填 | 说明                                                         |
| ---------------- | ------- | ---- | ------------------------------------------------------------ |
| employeeCourseId | Integer | 是   | 选课记录ID（employee_course 表主键），可从 3.9 查询结果的 `id` 字段获取 |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": "退课成功"
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号    | 测试场景                                | Body参数                                  | 预期结果                                 |
| ----------- | --------------------------------------- | ----------------------------------------- | ---------------------------------------- |
| TC-3.11-001 | 正常退课（ENROLLED→DROPPED）            | employeeCourseId=11（示例 ENROLLED 记录） | 200，退课成功，enrolled -1，员工收到通知 |
| TC-3.11-201 | 选课记录不存在                          | employeeCourseId=9999                     | 500，"选课记录不存在"                    |
| TC-3.11-202 | 记录已是DROPPED状态                     | employeeCourseId=11（示例 DROPPED 记录）  | 500，"该记录已是退课状态"                  |
| TC-3.11-203 | 记录是COMPLETED状态（已完成不允许退课） | employeeCourseId=1（示例 COMPLETED 记录） | 500，"已完成的选课记录不允许退课"        |
| TC-3.11-901 | 权限：employee越权                      | employeeCourseId=11（用employeeToken）    | 403，权限不足                            |

**各测试用例 Body**

```json
// TC-3.11-001 正常退课（示例：id=11 为 ENROLLED 记录）
{
  "employeeCourseId": 11
}
```

```json
// TC-3.11-201 记录不存在
{
  "employeeCourseId": 9999
}
```

```json
// TC-3.11-202 已是 DROPPED 状态
{
  "employeeCourseId": 11
}
```

```json
// TC-3.11-203 已完成记录（先用 3.9 查出 status=COMPLETED 的记录 id）
{
  "employeeCourseId": 1
}
```

```json
// TC-3.11-901 权限：employee越权
// ⚠️ 将 Authorization 覆盖为 {{employeeToken}}，Body 保持正常内容
{
  "employeeCourseId": 11
}
```

**业务规则**

1. 只允许 ENROLLED → DROPPED，其他状态转换一律拒绝
2. COMPLETED 状态的选课记录不允许退课（已完成培训，不可撤销）
3. 管理员操作**不受课程开始日期限制**（员工退课受日期限制，管理员不受）
4. 退课成功后课程 enrolled 自动 -1
5. 退课成功后系统向目标员工发送通知："管理员已将您从课程中退课：[课程名]"

**测试前置条件**

- TC-3.11-001：可先通过 3.10 为员工报名一门课程，获取返回或查询 3.9 拿到新记录的 `id`
- TC-3.11-203：通过 3.9 查询 `status=COMPLETED` 的记录，取其 `id`

**前端集成说明**

| 场景       | 建议                                                         |
| ---------- | ------------------------------------------------------------ |
| 员工详情页 | 展示员工选课列表（来自 3.9，过滤 status=ENROLLED），对每条 ENROLLED 记录提供"退课"按钮，传 id |
| 课程详情页 | 展示该课程的 ENROLLED 人员列表（来自 3.9，传 courseId），提供"移除学员"按钮 |
| 批量退课   | 循环调用此接口（每次一个 employeeCourseId）                  |

**接口备注与改进建议**

- 退课成功后前端应刷新课程 enrolled 字段（调用 3.3 或局部更新）
- 可结合 3.9 过滤 `status` 参数来筛选不同状态的选课记录
- employeeCourseId 来源：3.9 返回结果中的 `id` 字段

---

### 3.12 录入成绩 🔐 

**功能描述**: 管理员为员工的选课记录录入成绩，录入后选课状态自动变为 COMPLETED

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/course/record-grade`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN + SUPER_ADMIN

**请求Body参数 (raw JSON)**

| Key              | Value示例 | Description                                 |
| ---------------- | --------- | ------------------------------------------- |
| employeeCourseId | 2         | 选课记录ID（employee_course表的id）（必填） |
| score            | 90.5      | 成绩，0-100，支持小数（必填）               |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": "成绩录入成功"
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号    | 测试场景             | Body关键字段                          | 预期结果                       |
| ----------- | -------------------- | ------------------------------------- | ------------------------------ |
| TC-3.12-001 | 正常录入成绩（小数） | employeeCourseId=6, score=90.5        | 200，录入成功，状态变COMPLETED |
| TC-3.12-002 | 录入整数成绩         | employeeCourseId=8, score=85          | 200，录入成功                  |
| TC-3.12-201 | 成绩超过100          | score=101                             | 错误，成绩应在0-100之间        |
| TC-3.12-202 | 成绩为负数           | score=-5                              | 错误，成绩应在0-100之间        |
| TC-3.12-203 | 选课记录不存在       | employeeCourseId=999                  | 错误，记录不存在               |
| TC-3.12-204 | 对COMPLETED记录重复录入 | employeeCourseId=1（COMPLETED状态）     | 错误，只能给已报名状态的记录录入成绩  |
| TC-3.12-901 | 权限：employee越权   | employeeCourseId=6（用employeeToken） | 403，权限不足                  |

**各测试用例 Body**

```json
// TC-3.12-001 正常录入成绩（小数）（id=6：E002对C004的ENROLLED记录）
{
  "employeeCourseId": 6,
  "score": 90.5
}
```

```json
// TC-3.12-002 录入整数成绩（id=8：E002对C007的ENROLLED记录）
{
  "employeeCourseId": 8,
  "score": 85
}
```

```json
// TC-3.12-201 成绩超过100
{
  "employeeCourseId": 6,
  "score": 101
}
```

```json
// TC-3.12-202 成绩为负数
{
  "employeeCourseId": 6,
  "score": -5
}
```

```json
// TC-3.12-203 选课记录不存在
{
  "employeeCourseId": 999,
  "score": 90.5
}
```

```json
// TC-3.12-204 对已完成记录重复录入（先用 TC-3.12-001 完成录入后 id=6 就是这种情况）
{
  "employeeCourseId": 6,
  "score": 95
}
```

```json
// TC-3.12-901 权限：employee无权录入成绩
// ⚠️ 将 Authorization 覆盖为 {{employeeToken}}，Body保持正常内容
{
  "employeeCourseId": 6,
  "score": 90.5
}
```

**业务规则**

1. 成绩范围：0-100，支持小数（如 90.5）
2. 录入成绩后，选课状态自动更新为 COMPLETED
3. 一旦录入成绩（状态变为 COMPLETED），**不可再次修改**；接口只允许对 ENROLLED 状态记录录入，若需修正成绩请联系管理员直接修改表数据
4. employeeCourseId 为 employee_course 表的主键 id，非员工 id

**前端集成说明**

| 场景         | 建议                                                |
| ------------ | --------------------------------------------------- |
| 成绩录入表单 | 通过 3.9 查询选课列表，点击某条记录后弹出录入对话框 |
| 重复录入   | 状态已是 COMPLETED 时后端拒绝，前端应禁用已完成记录的录入按钒    |
| 录入后刷新   | 成功后刷新选课列表，status 应变为 COMPLETED         |

**接口备注与改进建议**

- employeeCourseId 是选课记录 id（employee_course 表主键），前端需从 3.9 返回的列表中取 id 字段
- 建议增加批量录入接口，支持一次性录入多条记录

---

### 3.13 查询全部课程列表 📖

**功能描述**: 返回所有状态为 ACTIVE 的课程全量列表（不分页），用于前端下拉选择器、报名展示等需要全量课程数据的场景

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/course/list`
- **权限**: 📖 ALL（所有角色均可访问）

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "id": 4,
      "name": "领导力与管理能力提升",
      "no": "C004",
      "description": "适宜中层管理人员",
      "times": "32",
      "teacher": "刘老师",
      "location": "研训底 A101",
      "startDate": "2026-04-01",
      "endDate": "2026-05-15",
      "capacity": 25,
      "enrolled": 3,
      "status": "ACTIVE"
    }
  ]
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号      | 测试场景             | URL 关键参数 | 预期结果                                    |
| ------------ | -------------------- | ------------ | ----------------------------------------------- |
| TC-3.13-001  | 查询全部 ACTIVE 课程  | 无           | 200，data 是数组，每个元素 status 均为 ACTIVE |
| TC-3.13-002  | 应返回所有 ACTIVE 课程 | 无           | 200，data.length 与 3.2 status=ACTIVE 分页总条数一致 |
| TC-3.13-901  | 未登录访问          | 无（无 Token）   | 401，未授权                                     |

**各测试用例 URL**

```
// TC-3.13-001 查询全部 ACTIVE 课程
GET {{baseUrl}}/api/course/list

// TC-3.13-002 对比 3.2 的 status=ACTIVE 分页结果
GET {{baseUrl}}/api/course/list
```

**业务规则**

1. 只返回状态为 `ACTIVE` 的课程，`INACTIVE` 课程不包含在内
2. 按开课日期倒序排列（`start_date DESC`）
3. 不接受任何分页参数，`data` 直接是数组，无分页布局

**前端集成说明**

| 场景                 | 建议                                                |
| -------------------- | -------------------------------------------------- |
| 管理员为员工报名课程时     | 调用本接口获取可选课程列表，填充课程下拉选择器 |
| 员工选课前展示可选课程列表 | 可用本接口替换 3.2 分页接口，避免翻页操作       |

---

### 课程自动停用（定时任务） ⚙️

**功能描述**: 系统每天凌晨 00:05 自动检查所有 ACTIVE 课程，将 `end_date` 早于当天日期（即已结束）的课程状态批量更新为 INACTIVE，防止员工报名已结束的课程。

**实现方式**: Spring Boot `@Scheduled` 定时任务（非 HTTP 接口，无需手动调用）

**技术细节**

| 项目        | 说明                                          |
| ----------- | --------------------------------------------- |
| 定时任务类  | `com.example.task.CourseAutoDeactivateTask`   |
| 执行频率    | 每天 00:05（cron: `0 5 0 * * *`）             |
| 触发条件    | `end_date < CURDATE()` 且 `status = 'ACTIVE'` |
| 执行动作    | 批量 `UPDATE course SET status = 'INACTIVE'`  |
| 前置依赖    | 主类 `@EnableScheduling` 已开启               |
| Mapper 方法 | `CourseMapper.deactivateExpiredCourses()`     |

**执行 SQL**

```sql
UPDATE course SET status = 'INACTIVE' WHERE status = 'ACTIVE' AND end_date < CURDATE()
```

**日志输出示例**

```
[CourseAutoDeactivate] 开始检查过期课程，当前日期：2026-03-21
[CourseAutoDeactivate] 已将 3 门过期课程自动停用（ACTIVE → INACTIVE）
```

或无过期课程时：

```
[CourseAutoDeactivate] 开始检查过期课程，当前日期：2026-03-21
[CourseAutoDeactivate] 无过期课程需要停用
```

**验证方法**

由于定时任务在凌晨自动执行，可通过以下方式验证：

1. **查看日志**：服务器启动后等待 00:05，检查控制台/日志文件中出现 `[CourseAutoDeactivate]` 日志
2. **数据库验证**：运行初始化脚本后，数据库中 C001（end_date=2025-09-15）、C002（end_date=2025-10-10）、C003（end_date=2025-11-12）三门课程状态为 ACTIVE，定时任务执行后应变为 INACTIVE
3. **3.2 接口对比**：在定时任务执行前后分别调用 3.2 分页查询，对比返回结果中 C001/C002/C003 的 status 字段变化

**测试用例表（手动验证）**

| 用例编号    | 测试场景             | 验证步骤                                                     | 预期结果                   |
| ----------- | -------------------- | ------------------------------------------------------------ | -------------------------- |
| TC-3.14-001 | 过期课程自动停用     | 初始化数据库 → 启动服务器 → 等定时任务执行（或临时修改cron为每分钟） → 调用3.2查C001 | C001 status 变为 INACTIVE  |
| TC-3.14-002 | 未过期课程不受影响   | 同上 → 调用3.2查C006（end_date=2026-04-15）                  | C006 status 仍为 ACTIVE    |
| TC-3.14-003 | 已停用课程不重复处理 | 同上 → 调用3.2查C011（本就是INACTIVE）                       | C011 保持 INACTIVE，无异常 |

**种子数据中的过期课程（初始化后待自动停用）**

| 课程编号 | 课程名称         | end_date   | 初始status | 任务执行后 |
| -------- | ---------------- | ---------- | ---------- | ---------- |
| C001     | 银行业务基础培训 | 2025-09-15 | ACTIVE     | → INACTIVE |
| C002     | 风险管理与合规   | 2025-10-10 | ACTIVE     | → INACTIVE |
| C003     | 客户服务技巧     | 2025-11-12 | ACTIVE     | → INACTIVE |

> 💡 **开发调试提示**：如需立即触发任务而不等凌晨，可临时将 cron 表达式改为 `0 */1 * * * *`（每分钟执行一次），验证后改回 `0 5 0 * * *`。

**业务规则**

1. 仅影响 `status = 'ACTIVE'` 且 `end_date < 当天` 的课程
2. 已经是 INACTIVE 的课程不受影响（WHERE 条件自动过滤）
3. 进行中课程（start_date 已过但 end_date 未到）不受影响，保持 ACTIVE
4. 停用后，该课程在选课接口（3.6）会被拦截："该课程已停用，无法报名"
5. 管理员仍可通过 3.4 手动将课程状态改回 ACTIVE（如延期开课场景）

**接口备注与改进建议**

- 当前定时任务仅修改 status，不发送通知。如需在课程自动停用时通知管理员或已选课员工，可在定时任务中增加通知逻辑
- 可扩展为课程即将开始提醒（如 start_date 前3天通知已选课员工）

## 四、请假管理模块 (LeaveRequestController)

**Controller文件**: `com.example.controller.LeaveRequestController`  
**模块说明**: 员工提交请假申请、管理员审批、请假记录查询和统计  
**权限说明**: 
- 👤 员工专属操作（4.1/4.2/4.3/4.4）：EMPLOYEE，admin / superAdmin 无权调用
- 🔐 管理员操作（4.5/4.6/4.7/4.8/4.9/4.10/4.11）：ADMIN + SUPER_ADMIN，employee无权访问

---

### 4.1 提交请假申请 👤 

**功能描述**: 员工提交请假申请

**接口信息**
- **请求方法**: `POST`
- **请求路径**: `/api/leave-request/submit`
- **Content-Type**: `application/json`
- **权限**: 👤 EMPLOYEE

**请求Body参数 (raw JSON)**

| Key | Value示例 | Description |
|-----|----------|-------------|
| leaveType | SICK | 请假类型：SICK/PERSONAL/ANNUAL/OTHER |
| startDate | 2025-11-01 | 开始日期，格式：YYYY-MM-DD |
| endDate | 2025-11-02 | 结束日期，格式：YYYY-MM-DD |
| reason | 身体不适需要休息 | 请假原因 |

> ⚠️ `employeeId` 和 `employeeName` 由后端从 JWT Token 自动提取，请求 Body 中无需传递（传了也会被忽略）。  
> `days` 字段由后端根据 `startDate` 和 `endDate` 自动计算（含首尾两端的整数天数），无需前端传递。

**请假类型说明 (leaveType)**
- `SICK` - 病假
- `PERSONAL` - 事假
- `ANNUAL` - 年假
- `OTHER` - 其他

**返回数据结构**

```json
{
  "code": 200,
  "msg": "请假申请提交成功",
  "data": { "id": 8 }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | Body关键字段 | 预期结果 |
|---------|---------|------------|----------|
| TC-4.1-001 | 正常病假申请 | leaveType=SICK, startDate/endDate当天+2 | 200，提交成功，data包含新记录id |
| TC-4.1-002 | 年假申请 | leaveType=ANNUAL, startDate/endDate | 200，提交成功，data包含新记录id |
| TC-4.1-003 | 同一天请假（1天） | leaveType=PERSONAL, startDate=endDate | 200，days自动计算为1 |
| TC-4.1-004 | 请假原因为空 | 不传reason字段 | 错误，请假原因不能为空 |
| TC-4.1-005 | 请假类型错误 | leaveType=INVALID | 错误，请假类型不正确 |
| TC-4.1-006 | 结束日期早于开始日期 | startDate=2026-03-10, endDate=2026-03-05 | 错误，日期不合法 |

**各测试用例 Body**

```json
// TC-4.1-001 正常病假申请（使用 employeeToken）
{
  "leaveType": "SICK",
  "startDate": "2026-04-01",
  "endDate": "2026-04-02",
  "reason": "身体不适需要休息"
}
```

```json
// TC-4.1-002 年假申请
{
  "leaveType": "ANNUAL",
  "startDate": "2026-04-10",
  "endDate": "2026-04-12",
  "reason": "年假出游"
}
```

```json
// TC-4.1-003 同一天请假（事假 1 天，days 由后端自动计算为 1）
{
  "leaveType": "PERSONAL",
  "startDate": "2026-04-05",
  "endDate": "2026-04-05",
  "reason": "办理个人事务"
}
```

```json
// TC-4.1-004 请假原因为空
{
  "leaveType": "SICK",
  "startDate": "2026-04-01",
  "endDate": "2026-04-02"
}
```

```json
// TC-4.1-005 请假类型错误
{
  "leaveType": "INVALID",
  "startDate": "2026-04-03",
  "endDate": "2026-04-04",
  "reason": "类型错误测试"
}
```

```json
// TC-4.1-006 结束日期早于开始日期
{
  "leaveType": "SICK",
  "startDate": "2026-03-10",
  "endDate": "2026-03-05",
  "reason": "日期错误测试"
}
```

**业务规则**
1. 提交后状态默认为PENDING（待审批）
2. `days` 由系统根据 `startDate` 和 `endDate` 自动计算（含首尾两端，整数天数）；如 2026-04-01 至 2026-04-02 = 2 天，不支持半天请假
3. 开始日期不能早于结束日期，且不能是过去日期
4. 请假类型必须是四种之一（SICK/PERSONAL/ANNUAL/OTHER）
5. `employeeId` 和 `employeeName` 均从 JWT Token 自动读取，客户端不需传入
6. 成功后 `data.id` 返回新记录 ID，可用于前端跳转详情页

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 员工填写完请假申请表单后点击"提交"按钮 |
| **请求构造** | 从表单获取 `leaveType`、`startDate`、`endDate`、`reason`；`employeeId`/`employeeName` 由后端从 JWT 自动读取，无需前端传递 |
| **响应处理** | 成功时：`ElMessage.success('请假申请提交成功')`，并可用 `data.id` 跳转到详情页或刷新我的请假列表；失败时：`ElMessage.error(res.msg)` 展示业务错误（如日期冲突、格式错误等） |
| **注意事项** | 须携带 `Authorization: Bearer {{employeeToken}}`；日期格式必须为 `YYYY-MM-DD`；防重复提交：响应返回前禁用提交按钮 |

**接口备注与改进建议**

- **已知限制**：`days` 由系统自动计算，仅支持整数天，不支持半天请假
- **潜在改进**：可增加年假余额校验；冲突检测可配置是否允许跨状态重叠
- **前后端约定**：`leaveType` 前端显示映射：SICK→病假 / PERSONAL→事假 / ANNUAL→年假 / OTHER→其他；返回的 `data.id` 可用于后续详情跳转

---

### 4.2 撤回请假申请 👤

**功能描述**: 员工撤回自己提交的请假申请（仅PENDING状态可撤回）

**接口信息**
- **请求方法**: `DELETE`
- **请求路径**: `/api/leave-request/withdraw/{id}`
- **Content-Type**: `application/json`
- **权限**: 👤 EMPLOYEE

**Path 参数**

| Key | Value示例 | Description |
|-----|----------|-------------|
| id | 7 | 请假申请ID（URL路径参数，如 /withdraw/7） |

> ⚠️ 无需传输 Body。当前操作员工身份直接从 JWT Token 读取，防止员工伪造他人 ID 撤回别人的申请。

**返回数据结构**
```json
{
  "code": 200,
  "msg": "请假申请已撤回",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | URL | 预期结果 |
|---------|---------|-----|----------|
| TC-4.2-001 | 正常撤回 | /api/leave-request/withdraw/7（员工1的PENDING申请） | 200，撤回成功 |
| TC-4.2-002 | 撤回别人的申请 | /api/leave-request/withdraw/3（属于员工3） | 错误，只能撤回自己的请假申请 |
| TC-4.2-003 | 撤回已审批申请 | /api/leave-request/withdraw/1（员工1的APPROVED） | 错误，只能撤回待审批的申请 |
| TC-4.2-004 | 申请不存在 | /api/leave-request/withdraw/999 | 错误，申请不存在 |

**各测试用例 URL**

⚠️ 方法选 `DELETE`，无需 Body，仅设置 URL

```
// TC-4.2-001 正常撤回（员工1自己的PENDING申请，id=7）
DELETE {{baseUrl}}/api/leave-request/withdraw/7

// TC-4.2-002 撤回别人的申请（申请3属于员工3/张伟，JWT员工1无权）
DELETE {{baseUrl}}/api/leave-request/withdraw/3

// TC-4.2-003 撤回已审批申请（申请1是员工1的APPROVED记录）
DELETE {{baseUrl}}/api/leave-request/withdraw/1

// TC-4.2-004 申请不存在
DELETE {{baseUrl}}/api/leave-request/withdraw/999
```

**业务规则**
1. 只能撤回自己的申请
2. 只能撤回状态为PENDING的申请
3. 已审批（APPROVED/REJECTED）的申请不能撤回
4. 撤回后该记录会被删除

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 员工在"我的请假记录"列表中，对 PENDING 状态的申请点击"撤回"按钮并确认后触发 |
| **请求构造** | 从列表项获取请假申请的 `id`，拼入路径：`DELETE /api/leave-request/withdraw/{id}`，无需 Body |
| **响应处理** | 成功时：`ElMessage.success('请假申请已撤回')`，并从列表中移除该条记录或刷新列表；失败时：`ElMessage.error(res.msg)` |
| **注意事项** | 操作者身份由后端从 JWT 自动提取，无需传 `employeeId`；建议前端仅对 PENDING 状态申请显示"撤回"按钮以减少无效请求 |

**接口备注与改进建议**

- **已知限制**：撤回操作会物理删除记录，删除后无法恢复；如有审计需求，可改为软删除（引入 `WITHDRAWN` 状态）
- **潜在改进**：增加 `WITHDRAWN` 状态保留撤回历史，方便管理员核查
- **前后端约定**：仅对 `status = 'PENDING'` 的申请展示"撤回"按钮；撤回成功后需刷新列表以同步数据

### 4.3 修改请假申请 👤

**功能描述**: 员工修改自己的请假申请（仅PENDING状态可修改）

**接口信息**
- **请求方法**: `PUT`
- **请求路径**: `/api/leave-request/update`
- **Content-Type**: `application/json`
- **权限**: 👤 EMPLOYEE

**请求Body参数 (raw JSON)**

| Key | Value示例 | Description |
|-----|----------|-------------|
| id | 3 | 请假申请ID，必填 |
| leaveType | ANNUAL | 请假类型 (可选) |
| startDate | 2025-11-02 | 开始日期 (可选) |
| endDate | 2025-11-06 | 结束日期 (可选) |
| reason | 更新后的理由 | 请假原因 (可选) |

> ⚠️ `days` 由后端根据 `startDate`/`endDate` 重新计算，无需传递。

**返回数据结构**
```json
{
  "code": 200,
  "msg": "请假申请已更新",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | Body关键字段 | 预期结果 |
|---------|---------|------------|----------|
| TC-4.3-001 | 修改日期和天数 | id=7, startDate/endDate/days | 200，修改成功 |
| TC-4.3-002 | 只修改原因 | id=7, reason=新原因 | 200，修改成功 |
| TC-4.3-003 | 修改他人申请 | id=3（属于员工3） | 错误，无权操作 |
| TC-4.3-004 | 修改已审批申请 | id=1（员工1的APPROVED） | 错误，只能修改待审批的申请 |
| TC-4.3-005 | 申请不存在 | id=999 | 错误，申请不存在 |
| TC-4.3-006 | 缺少必填id | 不提供id字段 | 错误，申请ID不能为空 |

**各测试用例 Body**

```json
// TC-4.3-001 修改请假日期和原因（employee1的PENDING申请id=7）
{
  "id": 7,
  "startDate": "2026-03-12",
  "endDate": "2026-03-14",
  "reason": "时间调整"
}
```

```json
// TC-4.3-002 只修改请假原因（同一条PENDING申请）
{
  "id": 7,
  "reason": "更新请假原因：需要陪同家人就医"
}
```

```json
// TC-4.3-003 修改他人申请（申请3属于员工3/张伟，JWT员工1无权）
{
  "id": 3,
  "reason": "试图修改"
}
```

```json
// TC-4.3-004 修改已审批申请（申请1是员工1的APPROVED记录）
{
  "id": 1,
  "reason": "试图修改已审批"
}
```

```json
// TC-4.3-005 申请不存在
{
  "id": 999,
  "reason": "申请不存在测试"
}
```

```json
// TC-4.3-006 缺少必填id
{
  "reason": "缺失id测试"
}
```

**业务规则**
1. 只能修改自己的申请（employeeId 从 JWT 自动读取）
2. 只能修改状态为PENDING的申请
3. id 必填，其他字段可选
4. 只更新传入的字段

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 员工在"我的请假记录"中，对 PENDING 状态的申请点击"修改"按钮并提交编辑表单后触发 |
| **请求构造** | Body 必须包含 `id`，其余字段按实际修改传入；操作者身份由后端从 JWT 自动读取 |
| **响应处理** | 成功时：`ElMessage.success('请假申请已更新')`，关闭编辑弹窗并刷新列表；失败时：`ElMessage.error(res.msg)` |
| **注意事项** | `id` 字段必填；`days` 由后端根据 `startDate`/`endDate` 自动计算，前端无需传递；建议仅对 PENDING 状态申请显示"修改"按钮 |

**接口备注与改进建议**

- **已知限制**：未传的字段会从原记录中补全（非纯 PATCH 语义），修改后不会自动通知管理员重新审批
- **潜在改进**：修改申请后可重新触发通知管理员的逻辑
- **前后端约定**：`days` 由后端自动计算（整数天），前端直接展示后端返回值；日期格式统一为 `YYYY-MM-DD`

---

### 4.4 查询我的请假记录 👤

**功能描述**: 员工查询自己的所有请假记录

**接口信息**
- **请求方法**: `GET`
- **请求路径**: `/api/leave-request/my-list`
- **权限**: 👤 EMPLOYEE

**返回数据结构**
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "id": 1,
      "employeeId": 1,
      "employeeName": "李明",
      "leaveType": "SICK",
      "startDate": "2025-10-20",
      "endDate": "2025-10-21",
      "days": 2.0,
      "reason": "感冒发烧需要休息",
      "status": "APPROVED",
      "approverId": 2,
      "approverName": "系统管理员",
      "approveTime": "2025-10-19 10:30:00",
      "approveComment": "同意，注意休息",
      "createTime": "2025-10-18 16:00:00"
    }
  ]
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | 预期结果 |
|---------|---------|----------|
| TC-4.4-001 | 查询当前登录员工的请假记录 | 200，返回当前登录员工的所有请假记录 |
| TC-4.4-002 | 记录为空 | 200，data为空列表 |

**各测试用例 URL**

无需传参，直接发送即可。

```
// TC-4.4-001 查询当前登录员工的请假记录
GET {{baseUrl}}/api/leave-request/my-list
```

**业务规则**
1. 返回该员工的所有请假记录
2. 包含所有状态（PENDING、APPROVED、REJECTED）
3. 按创建时间倒序排列

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 员工进入"我的请假"页面时触发（`onMounted` 加载数据） |
| **请求构造** | 无需任何参数，携带 `employeeToken` 即可；后端从 JWT 自动获取 `employeeId` |
| **响应处理** | 成功时：将 `data` 数组绑定到列表组件；若 `data` 为空数组则显示"暂无请假记录"文案 |
| **注意事项** | 此接口返回当前登录员工自己的所有状态记录，前端可用 tag 标签区分不同状态颜色 |

**接口备注与改进建议**

- **已知限制**：全量返回所有历史记录，无分页支持；若员工请假记录较多，可能影响性能
- **潜在改进**：增加分页支持，或增加 `status` 筛选参数以减少返回数据量
- **前后端约定**：`status` 枚举值前端显示映射：PENDING→"待审批"（橙色）/ APPROVED→"已批准"（绿色）/ REJECTED→"已拒绝"（红色）

---

### 4.5 分页查询所有请假申请 🔐 

**功能描述**: 管理员分页查询所有请假申请，支持按状态筛选

**接口信息**
- **请求方法**: `GET`
- **请求路径**: `/api/leave-request/page`
- **权限**: 🔐 ADMIN

**请求参数 (Params)**

| Key | Value示例 | Description |
|-----|----------|-------------|
| pageNum | 1 | 页码，从1开始，最小值1 |
| pageSize | 10 | 每页条数，范围 1-200 |
| status | PENDING | 状态：PENDING/APPROVED/REJECTED (可选) |
| sortBy | — | 排序字段: id, leaveType, startDate, endDate, days, status, createTime, employeeName。默认按 status 优先级 + create_time DESC |
| sortOrder | desc | 排序方向: asc / desc |

**返回数据结构**
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "total": 6,
    "list": [
      {
        "id": 2,
        "employeeId": 2,
        "employeeName": "王芳",
        "leaveType": "PERSONAL",
        "startDate": "2025-10-25",
        "endDate": "2025-10-25",
        "days": 1.0,
        "reason": "家中有事需要处理",
        "status": "PENDING",
        "createTime": "2025-10-24 09:00:00"
      }
    ],
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | Params | 预期结果 |
|---------|---------|--------|---------|
| TC-4.5-001 | 查询待审批 | status=PENDING | 返回所有待审批的请假 |
| TC-4.5-002 | 查询已批准 | status=APPROVED | 返回所有已批准的请假 |
| TC-4.5-003 | 查询已拒绝 | status=REJECTED | 返回所有已拒绝的请假 |
| TC-4.5-004 | 查询所有 | 不传status | 返回所有请假记录 |

**各测试用例 Bulk Edit 参数**

```
// TC-4.5-001 查询所有待审批的请假
pageNum:1
pageSize:10
status:PENDING
```

```
// TC-4.5-002 查询所有已批准的请假
pageNum:1
pageSize:10
status:APPROVED
```

```
// TC-4.5-003 查询所有已拒绝的请假
pageNum:1
pageSize:10
status:REJECTED
```

```
// TC-4.5-004 查询所有请假记录（不传status）
pageNum:1
pageSize:10
```

```
// TC-4.5-201 pageNum 为 0（下界越界）
pageNum:0
pageSize:10
```

```
// TC-4.5-202 pageSize 超出上限
pageNum:1
pageSize:201
```

**业务规则**
1. 管理员可以查看所有员工的请假记录
2. 按创建时间倒序排列
3. 待审批的记录优先显示

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员进入请假管理页面时加载，以及切换分页/状态筛选选项时重新触发 |
| **请求构造** | `pageNum`/`pageSize` 从分页组件获取（默认 1/10）；`status` 从筛选下拉框获取（不选则不传） |
| **响应处理** | 成功时：将 `data.list` 绑定到表格，`data.total` 绑定到分页组件总条数；失败时：`ElMessage.error(res.msg)` |
| **注意事项** | `pageNum` 最小值为 1，`pageSize` 范围 1-200，超出范围后端返回业务错误；需携带 `adminToken` |

**接口备注与改进建议**

- **已知限制**：仅支持按 `status` 精确筛选，不支持按员工姓名/工号模糊搜索；排序固定为创建时间倒序
- **潜在改进**：增加 `keyword` 模糊搜索（员工姓名/工号）；增加 `startDate`/`endDate` 区间筛选
- **前后端约定**：`pageNum` 从 1 开始，分页组件需注意；`pageSize` 建议默认值 10，最大 200

---

### 4.6 根据ID查询请假详情 🔐

**功能描述**: 管理员查询指定请假申请的详细信息（员工请用 4.4 查看自己的记录）

**接口信息**
- **请求方法**: `GET`
- **请求路径**: `/api/leave-request/{id}`
- **权限**: 🔐 ADMIN（employee 无权）

**请求参数 (Path Variable)**

| Key | Value示例 | Description |
|-----|----------|-------------|
| id | 1 | 请假申请ID |

**返回数据结构**
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "id": 1,
    "employeeId": 1,
    "employeeName": "李明",
    "leaveType": "SICK",
    "startDate": "2025-10-20",
    "endDate": "2025-10-21",
    "days": 2.0,
    "reason": "感冒发烧需要休息",
    "status": "APPROVED",
    "approverId": 2,
    "approverName": "系统管理员",
    "approveTime": "2025-10-19 10:30:00",
    "approveComment": "同意，注意休息",
    "createTime": "2025-10-18 16:00:00",
    "updateTime": "2025-10-19 10:30:00"
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | URL | 预期结果 |
|---------|---------|-----|----------|
| TC-4.6-001 | 查询存在的申请 | /api/leave-request/1 | 200，返回请假详细信息 |
| TC-4.6-002 | 查询不存在的申请 | /api/leave-request/999 | 错误，申请不存在 |

**各测试用例 URL**

```
// TC-4.6-001 查询存在的申请
GET {{baseUrl}}/api/leave-request/1
```

```
// TC-4.6-002 查询不存在的申请
GET {{baseUrl}}/api/leave-request/999
```

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员在请假列表中点击某条记录的"查看详情"按钮时触发 |
| **请求构造** | 从列表项获取请假申请的 `id`，拼入路径：`GET /api/leave-request/{id}` |
| **响应处理** | 成功时：将 `data` 对象展示在详情弹窗中；失败时：`ElMessage.error(res.msg)` |
| **注意事项** | 此接口仅限管理员（ADMIN/SUPER_ADMIN）访问；员工查询自己的记录请用 4.4（my-list）；须携带 `adminToken` |

**接口备注与改进建议**

- **已知限制**：员工无法通过此接口查询单条请假详情；如需支持，需新增 ALL 权限的详情接口并加所有权校验
- **潜在改进**：后续可增加审批流水记录（若引入审批历史记录表）
- **前后端约定**：`approveTime` 格式为 `yyyy-MM-dd HH:mm:ss`，前端按需格式化展示

---

### 4.7 批准请假申请 🔐 

**功能描述**: 管理员批准员工的请假申请

**接口信息**
- **请求方法**: `PUT`
- **请求路径**: `/api/leave-request/approve/{id}`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN

**Path 参数**

| Key | Value示例 | Description |
|-----|----------|-------------|
| id | 2 | 请假申请ID（URL路径参数，如 /approve/2） |

**请求Body参数 (raw JSON)**

| Key | Value示例 | Description |
|-----|----------|-------------|
| approveComment | 同意请假 | 审批意见 (可选) |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "请假已批准",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | URL | Body关键字段 | 预期结果 |
|---------|---------|-----|------------|----------|
| TC-4.7-001 | 正常批准 | /approve/2 | approveComment=同意请假 | 200，批准成功 |
| TC-4.7-002 | 批准不存在的申请 | /approve/999 | approveComment=同意 | 错误，申请不存在 |
| TC-4.7-003 | 批准非PENDING状态 | /approve/1（已APPROVED） | approveComment=再次批准测试 | 错误，只能审批待审批的申请 |
| TC-4.7-004 | 不填审批意见（可选字段） | /approve/2 | Body为空 {} | 200，批准成功（approveComment可选） |

**各测试用例 Body**

```json
// TC-4.7-001 正常批准（URL: PUT {{baseUrl}}/api/leave-request/approve/2）
{
  "approveComment": "同意请假，注意休息"
}
```

```json
// TC-4.7-002 批准不存在的申请（URL: PUT {{baseUrl}}/api/leave-request/approve/999）
{
  "approveComment": "同意"
}
```

```json
// TC-4.7-003 批准非PENDING状态（URL: PUT {{baseUrl}}/api/leave-request/approve/1，申请1已是APPROVED）
{
  "approveComment": "再次批准测试"
}
```

```json
// TC-4.7-004 不填审批意见（approveComment为可选字段，URL: PUT {{baseUrl}}/api/leave-request/approve/2）
{}
```

**业务规则**
1. 只能审批状态为PENDING的申请
2. 审批后状态更新为APPROVED
3. 记录审批人、审批时间和审批意见
4. approveComment可选，可以不填

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员在请假审批列表中对 PENDING 状态申请点击"批准"并确认后触发 |
| **请求构造** | 路径参数 `id` 从列表项获取；`approveComment` 从审批意见输入框获取（可为空，传空 Body `{}` 亦可） |
| **响应处理** | 成功时：`ElMessage.success('请假已批准')`，刷新待审批列表；失败时：`ElMessage.error(res.msg)` |
| **注意事项** | 批准人身份由后端从 JWT 自动读取；建议前端增加二次确认弹窗防止误操作；须携带 `adminToken` |

**接口备注与改进建议**

- **已知限制**：审批后无法撤销
- **潜在改进**：批准后可触发通知给员工（告知审批结果）
- **前后端约定**：批准操作仅对 PENDING 状态有效，前端可仅对 PENDING 状态展示"批准"按钮

---

### 4.8 拒绝请假申请 🔐 

**功能描述**: 管理员拒绝员工的请假申请

**接口信息**
- **请求方法**: `PUT`
- **请求路径**: `/api/leave-request/reject/{id}`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN

**Path 参数**

| Key | Value示例 | Description |
|-----|----------|-------------|
| id | 6 | 请假申请ID（URL路径参数，如 /reject/6） |

**请求Body参数 (raw JSON)**

| Key | Value示例 | Description |
|-----|----------|-------------|
| approveComment | 人手不足，不予批准 | 拒绝理由，必填 |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "请假已拒绝",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | URL | Body关键字段 | 预期结果 |
|---------|---------|-----|------------|----------|
| TC-4.8-001 | 正常拒绝 | /reject/6（员工6/孙丽，PENDING） | approveComment=人手不足 | 200，拒绝成功 |
| TC-4.8-002 | 拒绝理由为空 | /reject/3 | 不传approveComment | 错误，拒绝原因不能为空 |
| TC-4.8-003 | 拒绝非PENDING状态 | /reject/1（已APPROVED） | approveComment=再次拒绝测试 | 错误，只能审批待审批的申请 |

**各测试用例 Body**

```json
// TC-4.8-001 正常拒绝（URL: PUT {{baseUrl}}/api/leave-request/reject/6，员工6/孙丽PENDING）
{
  "approveComment": "该时段人手紧张，建议调整时间"
}
```

```json
// TC-4.8-002 拒绝理由为空（不传approveComment）
{}
```

```json
// TC-4.8-003 拒绝非PENDING状态（URL: PUT {{baseUrl}}/api/leave-request/reject/1，申请1已是APPROVED）
{
  "approveComment": "再次拒绝测试"
}
```

**业务规则**
1. 只能拒绝状态为PENDING的申请
2. 拒绝时必须填写拒绝理由（approveComment）
3. 审批后状态更新为REJECTED
4. 记录审批人、审批时间和拒绝理由

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员在请假审批列表中对 PENDING 状态申请点击"拒绝"并填写理由后触发 |
| **请求构造** | 路径参数 `id` 从列表项获取；`approveComment`（拒绝理由）从输入框获取，必填 |
| **响应处理** | 成功时：`ElMessage.success('请假已拒绝')`，刷新待审批列表；失败时：`ElMessage.error(res.msg)` |
| **注意事项** | `approveComment` 为必填字段，前端须在提交前做非空校验，为空时禁止发送请求；拒绝人身份由后端从 JWT 自动读取 |

**接口备注与改进建议**

- **已知限制**：拒绝操作不可撤销；拒绝后当前不会自动通知员工
- **潜在改进**：拒绝后可触发通知给员工（告知拒绝理由）
- **前后端约定**：`approveComment` 对拒绝操作为必填，对批准操作为选填（4.7），前端 UI 应在两个操作中有所区分

---

### 4.9 统计待审批数量 🔐

**功能描述**: 统计当前待审批的请假申请数量

**接口信息**
- **请求方法**: `GET`
- **请求路径**: `/api/leave-request/pending-count`
- **权限**: 🔐 ADMIN
- **参数**: 无

**完整URL示例**
```
GET {{baseUrl}}/api/leave-request/pending-count
```

**返回数据结构**
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": 2
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | URL | 预期结果 |
|---------|---------|-----|----------|
| TC-4.9-001 | 统计待审批数量 | /api/leave-request/pending-count | 200，返回待审批数量（整数） |

**各测试用例 URL**

```
// TC-4.9-001 统计待审批数量
GET {{baseUrl}}/api/leave-request/pending-count
```

**业务规则**
1. 统计状态为PENDING的请假申请总数
2. 用于管理员首页待办事项提醒

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员进入系统首页时加载；可配合轮询（如每 60 秒）实时刷新待办数量 |
| **请求构造** | 无参数，携带 `adminToken` 直接发送 GET 请求 |
| **响应处理** | 成功时：将 `data` 值（整数）展示在"待审批请假"徽标或仪表盘卡片上；为 0 时可隐藏徽标 |
| **注意事项** | 此接口返回系统全局待审批总数，仅供管理员使用；须携带 `adminToken` |

**接口备注与改进建议**

- **已知限制**：仅返回总数，不区分员工；管理员需进入 4.5 分页查询才能看到具体申请
- **潜在改进**：可并入仪表盘汇总接口（与其他待办项数量合并返回，减少请求次数）
- **前后端约定**：`data` 返回 Integer 类型（直接是数字，非对象）；为 0 时前端可不显示或显示为 0

---

### 4.10 年度请假统计🔐

**功能描述**: 统计指定年份的请假情况

**接口信息**
- **请求方法**: `GET`
- **请求路径**: `/api/leave-request/yearly-stats`
- **权限**: 🔐 ADMIN

**请求参数 (Params)**

| Key | Value示例 | Description |
|-----|----------|-------------|
| year | 2025 | 年份，默认当前年份 (可选) |

**返回数据结构**
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "year": 2025,
    "totalRequests": 6,
    "approvedCount": 2,
    "rejectedCount": 1,
    "pendingCount": 3,
    "totalDays": 4.0
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | Params | 预期结果 |
|---------|---------|--------|----------|
| TC-4.10-001 | 查询2025年统计 | year=2025 | 200，返回2025年度统计数据 |
| TC-4.10-002 | 查询当前年份（不传参数） | （不填写参数） | 200，返回当前年份统计数据 |

**各测试用例 Bulk Edit 参数**

```
// TC-4.10-001 查询2025年统计
year:2025
```

```
// TC-4.10-002 查询当前年份（不填写任何参数，直接发送）
//year:2025
```

**业务规则**
1. 不传year参数时统计当前年份
2. 统计该年份所有请假记录

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员进入统计报表页面时加载；年份选择器变更时重新请求 |
| **请求构造** | `year` 参数从年份选择器获取；不传 `year` 则接口默认使用当前年份 |
| **响应处理** | 成功时：将 `data` 对象各字段分别绑定到统计卡片（总数、通过数、拒绝数、待审批数、总天数） |
| **注意事项** | 仅管理员可访问；须携带 `adminToken` |

**接口备注与改进建议**

- **已知限制**：统计范围是全体员工汇总数据，无法按部门/员工维度拆分
- **潜在改进**：增加按部门/员工维度的统计分组；增加与上一年对比的趋势数据
- **前后端约定**：`totalDays` 为 double 类型，统计 APPROVED 状态请假天数之和；前端按需保留 1 位小数展示

---

### 4.11 按类型统计请假 🔐

**功能描述**: 统计指定员工某年各类型请假的天数（员工查看自己请假记录请用 4.4）

**接口信息**
- **请求方法**: `GET`
- **请求路径**: `/api/leave-request/stats-by-type`
- **权限**: 🔐 ADMIN（employee 无权）

**请求参数 (Params)**

| Key | Value示例 | Description |
|-----|----------|-------------|
| employeeId | 1 | 员工ID |
| year | 2025 | 年份，默认当前年份 (可选) |

**返回数据结构**
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "leaveType": "SICK",
      "count": 1,
      "totalDays": 2.0
    },
    {
      "leaveType": "PERSONAL",
      "count": 0,
      "totalDays": 0.0
    },
    {
      "leaveType": "ANNUAL",
      "count": 0,
      "totalDays": 0.0
    },
    {
      "leaveType": "OTHER",
      "count": 0,
      "totalDays": 0.0
    }
  ]
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号 | 测试场景 | Params | 预期结果 |
|---------|---------|--------|----------|
| TC-4.11-001 | 查询员工12025年统计 | employeeId=1&year=2025 | 200，返回员工1的各类型请假统计 |
| TC-4.11-002 | 查询员工2当前年份统计 | employeeId=2 | 200，返回员工2当前年度统计 |

**各测试用例 Bulk Edit 参数**

```
// TC-4.11-001 查询员工12025年各类型请假统计
employeeId:1
year:2025
```

```
// TC-4.11-002 查询员工2当前年份
employeeId:2
//year:2025
```

**业务规则**
1. 只统计APPROVED状态的请假
2. 按请假类型分组统计
3. 返回各类型的次数和总天数

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员查看员工详情或请假统计报表时触发；通过 `employeeId` 指定要统计的员工 |
| **请求构造** | `employeeId` 从员工列表选中项获取（必填）；`year` 从年份选择器获取（可选，默认当前年） |
| **响应处理** | 成功时：将 `data` 数组渲染为饼图或柱状图，展示各请假类型的次数和天数 |
| **注意事项** | 此接口仅限管理员访问（ADMIN/SUPER_ADMIN）；`employeeId` 为必填参数，不传会报错；须携带 `adminToken` |

**接口备注与改进建议**

- **已知限制**：仅统计 APPROVED 状态的请假，PENDING 和 REJECTED 不计入；员工无法查询自己的分类统计
- **潜在改进**：可将此接口权限扩展为 ALL，并从 JWT 读取 `employeeId`，让员工也能查询自己的分类统计
- **前后端约定**：`leaveType` 枚举值前端显示映射：SICK→病假 / PERSONAL→事假 / ANNUAL→年假 / OTHER→其他；`totalDays` 为 double 类型

## 五、缺勤记录模块 (AbsenceRecordController)

**Controller文件**: `com.example.controller.AbsenceRecordController`  
**模块说明**: 管理员记录和管理员工缺勤情况，包括迟到、早退、旷工等  
**权限说明**: 

- 🔐 管理员：添加、修改、删除缺勤记录，查看所有记录和统计
- 👤 员工：查看自己的缺勤记录

### 仍存在的不足

1. **排列顺序**（已确认跳过）：Update/Delete 在 Page/Detail 之前，不符合标准顺序
2. **employeeName 冗余存储**：[add](vscode-file://vscode-app/e:/software/Microsoft VS Code/07ff9d6178/resources/app/out/vs/code/electron-browser/workbench/workbench.html) 接口从客户端接收 employeeName，与 employee 表可能不一致，理想做法是后端根据 employeeId 自动查询
3. **缺少 Controller 层 Bean Validation**：add/update 未使用 `@Valid` + DTO 注解做第一层格式校验，完全依赖 Service 层手动判空（B.1 审查清单的第一项）

### 5.1 添加缺勤记录 🔐 

**功能描述**: 管理员为员工添加缺勤记录

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/absence-record/add`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN

**请求Body参数 (raw JSON)**

| Key          | Value示例  | Description                       |
| ------------ | ---------- | --------------------------------- |
| employeeId   | 8          | 员工ID                            |
| employeeName | 吴静       | 员工姓名                          |
| absenceDate  | 2025-10-26 | 缺勤日期，格式：YYYY-MM-DD        |
| absenceType  | LATE       | 缺勤类型：LATE/EARLY/ABSENT/OTHER |
| reason       | 交通堵塞   | 缺勤原因 (可选)                   |
| remark       | 迟到20分钟 | 备注说明 (可选)                   |

**缺勤类型说明 (absenceType)**

- `LATE` - 迟到
- `EARLY` - 早退
- `ABSENT` - 旷工/缺勤
- `OTHER` - 其他

**返回数据结构**

```json
{
  "code": 200,
  "msg": "缺勤记录添加成功",
  "data": {
    "id": 9
  }
}
```

> ⚠️ `data.id` 为新增记录的自增主键，前端可用于跳转详情或后续操作。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
pm.test("返回新记录ID", () => pm.expect(res.data.id).to.be.a("number"));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                               | Body关键字段                                                 | 预期结果                                              |
| ---------- | -------------------------------------- | ------------------------------------------------------------ | ----------------------------------------------------- |
| TC-5.1-001 | 记录员工迟到                           | employeeId=8, absenceType=LATE                               | 200，添加成功，返回 data.id                           |
| TC-5.1-002 | 记录员工早退                           | employeeId=6, absenceType=EARLY                              | 200，添加成功，返回 data.id                           |
| TC-5.1-003 | 记录员工旷工                           | employeeId=7, absenceType=ABSENT                             | 200，添加成功，返回 data.id                           |
| TC-5.1-004 | 同一员工同日添加不同类型记录           | employeeId=8, absenceDate=2025-10-26, absenceType=EARLY      | 200，添加成功（同日可有不同类型：LATE + EARLY 并存）  |
| TC-5.1-100 | 最小必填项（不填可选字段）             | 只填employeeId/employeeName/absenceDate/absenceType          | 200，添加成功                                         |
| TC-5.1-200 | 员工ID为空                             | 不传employeeId字段                                           | 错误，员工ID不能为空                                  |
| TC-5.1-201 | 同一员工同日已有同类型记录（重复检测） | employeeId=8, absenceDate=2025-10-26, absenceType=LATE（与001相同） | 错误，该员工在该日期已有相同类型的缺勤记录            |
| TC-5.1-202 | 缺勤类型错误                           | absenceType=INVALID                                          | 错误，缺勤类型不正确，仅允许：LATE/EARLY/ABSENT/OTHER |
| TC-5.1-900 | 权限测试（员工Token访问）              | 同TC-5.1-001，Authorization覆盖为 {{employeeToken}}          | HTTP 403，权限不足                                    |

**各测试用例 Body**

```json
// TC-5.1-001 记录员工迟到（使用 adminToken）
{
  "employeeId": 8,
  "employeeName": "吴静",
  "absenceDate": "2025-10-26",
  "absenceType": "LATE",
  "reason": "交通堵塞",
  "remark": "迟到20分钟"
}
```

```json
// TC-5.1-002 记录员工早退
{
  "employeeId": 6,
  "employeeName": "孙丽",
  "absenceDate": "2025-10-26",
  "absenceType": "EARLY",
  "reason": "身体不适提前离开",
  "remark": "早退1小时"
}
```

```json
// TC-5.1-003 记录员工旷工
{
  "employeeId": 7,
  "employeeName": "周杰",
  "absenceDate": "2025-10-25",
  "absenceType": "ABSENT",
  "reason": "未请假擅自缺勤",
  "remark": "全天旷工"
}
```

```json
// TC-5.1-004 同一员工同日添加不同类型记录（当天既迟到又早退）
{
  "employeeId": 8,
  "employeeName": "吴静",
  "absenceDate": "2025-10-26",
  "absenceType": "EARLY",
  "reason": "身体不适提前离开",
  "remark": "早退1小时"
}
```

```json
// TC-5.1-100 最小必填项
{
  "employeeId": 9,
  "employeeName": "郑华",
  "absenceDate": "2025-10-24",
  "absenceType": "OTHER"
}
```

```json
// TC-5.1-200 员工ID为空
{
  "employeeName": "吴静",
  "absenceDate": "2025-10-26",
  "absenceType": "LATE",
  "reason": "缺失employeeId测试"
}
```

```json
// TC-5.1-201 同一员工同日已有记录（重复同类型）
{
  "employeeId": 8,
  "employeeName": "吴静",
  "absenceDate": "2025-10-26",
  "absenceType": "LATE",
  "reason": "交通堵塞（重复提交测试）",
  "remark": "同一天第二次迟到记录"
}
```

```json
// TC-5.1-202 缺勤类型错误
{
  "employeeId": 8,
  "employeeName": "吴静",
  "absenceDate": "2025-10-26",
  "absenceType": "INVALID",
  "reason": "类型错误测试"
}
```

```json
// TC-5.1-900 权限测试（Authorization 覆盖为 {{employeeToken}}），Body 同 TC-5.1-001
{
  "employeeId": 8,
  "employeeName": "吴静",
  "absenceDate": "2025-10-27",
  "absenceType": "LATE",
  "reason": "权限测试"
}
```

**业务规则**

1. employeeId、employeeName、absenceDate、absenceType为必填
2. reason和remark为可选
3. 同一员工同一天可以有多条缺勤记录（如既迟到又早退），但同类型不可重复
4. absenceDate不能是未来日期
5. 添加成功后 `data` 返回新记录 `{id}` ，前端可直接用于跳转详情

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员在「缺勤记录管理」页面点击「新增」按钮，填写表单后提交 |
| **请求构造** | employeeId/employeeName 从员工选择下拉框获取；absenceDate 从日期选择器获取；absenceType 从枚举下拉框获取 |
| **响应处理** | 成功：`ElMessage.success("添加成功")`，关闭弹窗并刷新列表；失败：`ElMessage.error(res.msg)` 显示具体错误 |
| **注意事项** | 需携带 Authorization header；absenceType 枚举值需前端映射为中文显示（LATE→迟到, EARLY→早退, ABSENT→旷工, OTHER→其他）；防重复提交（按钮 loading） |

**接口备注与改进建议**

- **已知限制**：不支持批量添加缺勤记录；employeeName 冗余存储，与 employee 表数据可能不一致
- **潜在改进**：可考虑根据 employeeId 自动查询 employeeName，避免前端传错；添加日期范围校验（不允许未来日期）
- **前后端约定**：absenceDate 格式固定为 `YYYY-MM-DD`；absenceType 枚举值大写：`LATE`/`EARLY`/`ABSENT`/`OTHER`

---

### 5.2 更新缺勤记录 🔐

**功能描述**: 管理员修改缺勤记录信息

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `/api/absence-record/update`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN

**请求Body参数 (raw JSON)**

| Key         | Value示例    | Description                              |
| ----------- | ------------ | ---------------------------------------- |
| id          | 1            | 缺勤记录ID，必填                         |
| absenceDate | 2025-10-26   | 缺勤日期 (可选)                          |
| absenceType | LATE         | 缺勤类型：LATE/EARLY/ABSENT/OTHER (可选) |
| reason      | 更新后的原因 | 缺勤原因 (可选)                          |
| remark      | 更新后的备注 | 备注说明 (可选)                          |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "缺勤记录更新成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景       | Body关键字段            | 预期结果             |
| ---------- | -------------- | ----------------------- | -------------------- |
| TC-5.2-001 | 更新原因和备注 | id=1, reason, remark    | 200，更新成功        |
| TC-5.2-002 | 修改缺勤类型   | id=2, absenceType=OTHER | 200，更新成功        |
| TC-5.2-003 | 只更新备注     | id=3, remark=新备注     | 200，更新成功        |
| TC-5.2-200 | 记录不存在     | id=999                  | 错误，缺勤记录不存在 |
| TC-5.2-201 | 缺少必填id     | 不传id字段              | 错误，缺勤记录ID不能为空 |
| TC-5.2-900 | 权限测试（员工Token访问） | 同TC-5.2-001，Authorization覆盖为 {{employeeToken}} | HTTP 403，权限不足 |

**各测试用例 Body**

```json
// TC-5.2-001 更新缺勤原因和备注
{
  "id": 1,
  "reason": "地铁故障导致迟到",
  "remark": "迟到25分钟，已提供证明"
}
```

```json
// TC-5.2-002 修改缺勤类型
{
  "id": 2,
  "absenceType": "OTHER",
  "remark": "特殊情况调整"
}
```

```json
// TC-5.2-003 只更新备注
{
  "id": 3,
  "remark": "已补打卡记录"
}
```

```json
// TC-5.2-200 记录不存在
{
  "id": 999,
  "reason": "记录不存在测试"
}
```

```json
// TC-5.2-201 缺少必填id
{
  "reason": "缺失id测试"
}
```

```json
// TC-5.2-900 权限测试（Authorization 覆盖为 {{employeeToken}}），Body 同 TC-5.2-001
{
  "id": 1,
  "reason": "权限测试",
  "remark": "权限测试"
}
```

**业务规则**

1. id字段必填
2. 其他字段可选，只更新传入的字段
3. 不能修改employeeId和employeeName

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员在缺勤记录列表页点击「编辑」按钮，修改表单内容后提交 |
| **请求构造** | id 从当前编辑行获取；只传递修改过的字段，未修改的字段不传（后端做局部合并） |
| **响应处理** | 成功：`ElMessage.success("更新成功")`，关闭编辑弹窗并刷新列表；失败：`ElMessage.error(res.msg)` |
| **注意事项** | 编辑前先通过 5.5 接口回填表单数据；absenceType 下拉框枚举值需与新增时保持一致 |

**接口备注与改进建议**

- **已知限制**：采用局部合并更新（PATCH 语义），未传字段保持原值；不能修改 employeeId 和 employeeName
- **潜在改进**：可增加乐观锁（version 字段）防止并发更新冲突
- **前后端约定**：id 为必传且必须为正整数；absenceType 修改时仍遵循 `LATE`/`EARLY`/`ABSENT`/`OTHER` 枚举约束

---

### 5.3 删除缺勤记录 🔐

**功能描述**: 管理员批量删除缺勤记录（单条删除传 `ids=[id]` 即可）

**接口信息**

- **请求方法**: `DELETE`
- **请求路径**: `{{baseUrl}}/api/absence-record/batch`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN

**请求Body参数 (raw JSON)**

| Key  | Type           | Value示例 | Description                          |
| ---- | -------------- | --------- | ------------------------------------ |
| ids  | List\<Integer\> | [1, 2, 3] | 要删除的缺勤记录ID数组，1~100条     |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "删除成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景             | Body                | 预期结果                 |
| ---------- | -------------------- | ------------------- | ------------------------ |
| TC-5.3-001 | 删除单条记录         | `{"ids": [1]}`      | 200，删除成功            |
| TC-5.3-002 | 批量删除多条记录     | `{"ids": [2, 3]}`   | 200，删除成功            |
| TC-5.3-200 | 删除不存在的记录     | `{"ids": [999]}`    | 错误，缺勤记录不存在     |
| TC-5.3-201 | ids为空数组          | `{"ids": []}`       | 错误，ids不能为空        |
| TC-5.3-900 | 权限测试（员工Token） | 同TC-5.3-001，Authorization覆盖为 {{employeeToken}} | HTTP 403，权限不足 |

**各测试用例 Body**

```json
// TC-5.3-001 删除单条记录
{
  "ids": [1]
}
```

```json
// TC-5.3-002 批量删除多条记录
{
  "ids": [2, 3]
}
```

```json
// TC-5.3-200 删除不存在的记录
{
  "ids": [999]
}
```

```json
// TC-5.3-201 ids为空数组
{
  "ids": []
}
```

```json
// TC-5.3-900 权限测试（Authorization 覆盖为 {{employeeToken}}）
{
  "ids": [1]
}
```

**业务规则**

1. 物理删除，数据无法恢复
2. 单次最多删除100条
3. 逐条校验记录存在性，任一条不存在则整体回滚
4. 建议只删除错误录入的记录，历史数据建议保留用于统计分析

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员在列表页勾选记录后点击「批量删除」按钮，或点击单行「删除」按钮 |
| **请求构造** | 单条删除：`{ids: [row.id]}`；批量删除：`{ids: selectedRows.map(r => r.id)}`；从表格选中行收集 |
| **响应处理** | 成功：`ElMessage.success("删除成功")`，刷新列表；失败：`ElMessage.error(res.msg)` 显示具体原因 |
| **注意事项** | 删除前需 `ElMessageBox.confirm` 二次确认；批量删除按钮在无选中行时应禁用（disabled） |

**接口备注与改进建议**

- **已知限制**：物理硬删除，无法恢复；缺勤记录无强关联表，无需级联检查
- **潜在改进**：可考虑引入软删除（deleted 字段）以支持数据恢复；可增加操作日志记录
- **前后端约定**：ids 为整数数组，长度 1~100；空数组返回错误

### 5.4 分页查询缺勤记录 🔐 

**功能描述**: 管理员分页查询所有缺勤记录，支持按员工和类型筛选

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `/api/absence-record/page`
- **权限**: 🔐 ADMIN

**请求参数 (Params)**

| Key          | Value示例 | Description                              | 校验规则                   |
| ------------ | --------- | ---------------------------------------- | -------------------------- |
| pageNum      | 1         | 页码，从1开始                            | `>= 1`，默认1              |
| pageSize     | 10        | 每页条数                                 | `1 ~ 200`，默认10          |
| employeeId   | 1         | 员工ID，筛选指定员工 (可选)              | 正整数                     |
| employeeName | 李明      | 员工姓名模糊搜索 (可选)                  | 字符串，模糊匹配           |
| absenceType  | LATE      | 缺勤类型：LATE/EARLY/ABSENT/OTHER (可选) | 枚举值                     |
| sortBy       | —         | 排序字段: id, absenceDate, absenceType, employeeName, createTime | 默认 absence_date DESC     |
| sortOrder    | desc      | 排序方向: asc / desc                     | —                          |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "total": 6,
    "list": [
      {
        "id": 1,
        "employeeId": 1,
        "employeeName": "李明",
        "absenceDate": "2025-10-10",
        "absenceType": "LATE",
        "reason": "交通堵塞",
        "remark": "迟到15分钟",
        "createTime": "2025-10-10 09:30:00"
      }
    ],
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景     | Params                        | 预期结果                 |
| ---------- | ------------ | ----------------------------- | ------------------------ |
| TC-5.4-001 | 查询所有记录 | pageNum=1&pageSize=10         | 200，返回所有缺勤记录    |
| TC-5.4-002 | 按类型查询   | pageNum=1&pageSize=10&absenceType=LATE | 200，返回所有迟到记录    |
| TC-5.4-003 | 按员工查询   | pageNum=1&pageSize=10&employeeId=1     | 200，返回员工1的所有记录 |
| TC-5.4-004 | 组合查询     | pageNum=1&pageSize=10&employeeId=3&absenceType=LATE | 200，返回员工3的迟到记录 |
| TC-5.4-005 | 按员工姓名模糊搜索 | pageNum=1&pageSize=10&employeeName=李 | 200，返回姓名包含"李"的员工缺勤记录 |
| TC-5.4-100 | pageSize=1（最小值边界） | pageNum=1&pageSize=1          | 200，每页只返回1条       |
| TC-5.4-101 | 大页码无数据 | pageNum=999&pageSize=10       | 200，list为空数组，total不变 |
| TC-5.4-200 | pageSize超上限 | pageNum=1&pageSize=999        | 错误，pageSize不能超过200 |
| TC-5.4-201 | pageNum=0    | pageNum=0&pageSize=10         | 错误，pageNum必须大于等于1 |
| TC-5.4-900 | 权限测试（员工Token） | 同TC-5.4-001，Authorization覆盖为 {{employeeToken}} | HTTP 403，权限不足 |

**各测试用例 Bulk Edit 参数**

```
// TC-5.4-001 查询所有缺勤记录
pageNum:1
pageSize:10
```

```
// TC-5.4-002 查询所有迟到记录
pageNum:1
pageSize:10
absenceType:LATE
```

```
// TC-5.4-003 查询员工1的全部缺勤记录
pageNum:1
pageSize:10
employeeId:1
```

```
// TC-5.4-004 查询员工3的迟到记录
pageNum:1
pageSize:10
employeeId:3
absenceType:LATE
```

```
// TC-5.4-005 按员工姓名模糊搜索
pageNum:1
pageSize:10
employeeName:李
```

```
// TC-5.4-100 pageSize=1 最小值边界
pageNum:1
pageSize:1
```

```
// TC-5.4-101 大页码无数据
pageNum:999
pageSize:10
```

```
// TC-5.4-200 pageSize超上限
pageNum:1
pageSize:999
```

```
// TC-5.4-201 pageNum=0
pageNum:0
pageSize:10
```

**业务规则**

1. 按缺勤日期倒序排列
2. 支持多条件组合查询
3. 管理员可以查看所有员工的缺勤记录
4. pageNum 最小为1，pageSize 范围 1~200

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员进入「缺勤记录管理」页面时首次加载，以及翻页/条件筛选变化时重新请求 |
| **请求构造** | pageNum/pageSize 从 el-pagination 组件获取；employeeId 从员工筛选下拉框获取；absenceType 从类型筛选下拉框获取 |
| **响应处理** | 成功：`data.list` 渲染表格，`data.total` 传给分页组件；失败：`ElMessage.error(res.msg)` |
| **注意事项** | absenceType 枚举值映射为中文列显示；筛选条件变化时应重置 pageNum=1；空结果时显示"暂无数据"占位 |

**接口备注与改进建议**

- **已知限制**：不支持按日期范围筛选；不支持自定义排序字段
- **潜在改进**：可增加 startDate/endDate 日期范围筛选参数
- **前后端约定**：分页返回结构为 PageInfo 标准格式（total/list/pageNum/pageSize/pages）；absenceType 筛选值大写

---

### 5.5 根据ID查询缺勤记录 🔐

**功能描述**: 管理员根据ID查询缺勤记录详情

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `/api/absence-record/{id}`
- **权限**: 🔐 ADMIN

**Path 参数**

| Key  | Value示例 | Description                                     |
| ---- | --------- | ----------------------------------------------- |
| id   | 1         | 缺勤记录ID（URL路径参数，如 /absence-record/1） |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "id": 1,
    "employeeId": 1,
    "employeeName": "李明",
    "absenceDate": "2025-10-10",
    "absenceType": "LATE",
    "reason": "交通堵塞",
    "remark": "迟到15分钟",
    "createTime": "2025-10-10 09:30:00",
    "updateTime": "2025-10-10 09:30:00"
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景         | URL                     | 预期结果              |
| ---------- | ---------------- | ----------------------- | --------------------- |
| TC-5.5-001 | 查询存在的记录   | /api/absence-record/1   | 200，返回缺勤记录详情 |
| TC-5.5-200 | 查询不存在的记录 | /api/absence-record/999 | 错误，缺勤记录不存在      |
| TC-5.5-900 | 权限测试（员工Token） | 同TC-5.5-001，Authorization覆盖为 {{employeeToken}} | HTTP 403，权限不足 |

**各测试用例 URL**

```
// TC-5.5-001 查询缺勤记录 id=1
GET {{baseUrl}}/api/absence-record/1

// TC-5.5-200 查询不存在的记录
GET {{baseUrl}}/api/absence-record/999
```

**业务规则**

1. 仅管理员可通过记录ID直接查询任意员工的缺勤详情
2. 员工无权访问此接口（应使用 5.6 查询自己的缺勤记录）
3. 返回完整的缺勤记录详细信息

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员点击缺勤记录列表中的某行「查看详情」按钮，或编辑前回填表单数据 |
| **请求构造** | id 从列表行数据的 row.id 获取，拼接到 URL 路径 |
| **响应处理** | 成功：渲染详情弹窗或详情页面；失败：`ElMessage.error(res.msg)` |
| **注意事项** | absenceType 枚举值映射为中文显示；时间字段格式化显示 |

**接口备注与改进建议**

- **已知限制**：返回完整实体对象，无敏感字段需要过滤
- **潜在改进**：可考虑返回关联的员工部门信息，丰富详情展示
- **前后端约定**：记录不存在时返回 `code: 500`，`msg: "缺勤记录不存在"`

---

### 5.6 查询我的缺勤记录 👤

**功能描述**: 员工查询自己的所有缺勤记录，员工ID从JWT Token中读取，无需传参，防止越权查询其他员工数据

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `/api/absence-record/my-list`
- **权限**: 👤 EMPLOYEE

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "id": 1,
      "employeeId": 1,
      "employeeName": "李明",
      "absenceDate": "2025-10-10",
      "absenceType": "LATE",
      "reason": "交通堵塞",
      "remark": "迟到15分钟",
      "createTime": "2025-10-10 09:30:00"
    }
  ]
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}，验证管理员是否被拒绝访问员工专属接口）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                   | 预期结果                            |
| ---------- | -------------------------- | ----------------------------------- |
| TC-5.6-001 | 查询当前登录员工的缺勤记录 | 200，返回当前登录员工的所有缺勤记录 |
| TC-5.6-900 | 权限测试（管理员Token访问） | 取决于后端权限配置，若 ADMIN 无 EMPLOYEE 角色则 403 |

**各测试用例 URL**

无需传参，直接发送即可。

```
// TC-5.6-001 查询当前登录员工的缺勤记录（使用 employeeToken）
GET {{baseUrl}}/api/absence-record/my-list
```

**业务规则**

1. 返回当前登录员工的所有缺勤记录（employeeId 从 JWT 读取）
2. 员工只能看到自己的记录，无法通过传参查询他人数据
3. 按缺勤日期倒序排列

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 员工进入「我的缺勤记录」页面时自动加载 |
| **请求构造** | 无需传参，后端从MJWT 自动提取 employeeId，只需携带 Authorization header |
| **响应处理** | 成功：`data` 数组渲染到表格；空数组时显示“暂无缺勤记录”；失败：`ElMessage.error(res.msg)` |
| **注意事项** | 使用 employeeToken 访问；返回是普通数组而非分页对象，无需分页组件 |

**接口备注与改进建议**

- **已知限制**：返回全量列表（无分页），当员工缺勤记录较多时可能影响性能
- **潜在改进**：可考虑改为分页查询，或增加日期范围筛选参数
- **前后端约定**：返回结构为 `data: [...]` 普通数组；employeeId 从 JWT 自动提取，不接受客户端传参

---

### 5.7 月度缺勤统计 🔐

**功能描述**: 统计指定月份的每日缺勤情况

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `/api/absence-record/monthly-stats`
- **权限**: 🔐 ADMIN

**请求参数 (Params)**

| Key       | Value示例 | Description         |
| --------- | --------- | ------------------- |
| yearMonth | 2025-10   | 年月，格式：YYYY-MM |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "absenceDate": "2025-10-10",
      "count": 1,
      "lateCount": 1,
      "earlyCount": 0,
      "absentCount": 0,
      "otherCount": 0
    },
    {
      "absenceDate": "2025-10-12",
      "count": 1,
      "lateCount": 0,
      "earlyCount": 1,
      "absentCount": 0,
      "otherCount": 0
    }
  ]
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景           | Params            | 预期结果                              |
| ---------- | ------------------ | ----------------- | ------------------------------------- |
| TC-5.7-001 | 查询2025年10月统计 | yearMonth=2025-10 | 200，返回10月每日缺勤统计             |
| TC-5.7-002 | 查询2025年11月统计 | yearMonth=2025-11 | 200，返回11月每日缺勤统计（可能为空） |
| TC-5.7-100 | 未来月份（无数据） | yearMonth=2099-01 | 200，data 为空数组 |
| TC-5.7-200 | yearMonth 缺失 | 不传 yearMonth | 业务异常，提示年月不能为空 |
| TC-5.7-201 | yearMonth 格式错误 | yearMonth=2025/10 | 业务异常或空结果 |
| TC-5.7-900 | 权限测试（Employee） | yearMonth=2025-10，Token 覆盖为 `{{employeeToken}}` | HTTP 403 |

**各测试用例 Bulk Edit 参数**

```
// TC-5.7-001 查询2025年10月月度缺勤统计
yearMonth:2025-10
```

```
// TC-5.7-002 查询2025年11月月度缺勤统计
yearMonth:2025-11
```

```
// TC-5.7-100 未来月份（无数据）
yearMonth:2099-01
```

```
// TC-5.7-200 yearMonth 缺失（不传参数，直接发送）
```

```
// TC-5.7-201 yearMonth 格式错误
yearMonth:2025/10
```

```
// TC-5.7-900 权限测试（Authorization 覆盖为 {{employeeToken}}）
yearMonth:2025-10
```

**业务规则**

1. 统计指定月份每天的缺勤情况
2. 按日期分组统计总数和各类型数量
3. 用于月度考勤报表

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员在「考勤统计」页面选择某个月份后加载，或默认加载当前月份 |
| **请求构造** | yearMonth 从日期选择器获取，格式化为 `YYYY-MM` |
| **响应处理** | 成功：`data` 数组渲染为日历热力图或柱状图；空数组时显示“该月无缺勤记录” |
| **注意事项** | yearMonth 为必传参数；返回数据按日期分组，前端可用 ECharts 等图表库可视化 |

**接口备注与改进建议**

- **已知限制**：只能按月统计，不支持跨月范围查询
- **潜在改进**：可增加缓存（历史月份数据不变）；可增加按部门筛选
- **前后端约定**：yearMonth 格式 `YYYY-MM`；返回结果按 absenceDate 升序排列

---

### 5.8 按类型统计员工缺勤 🔐

**功能描述**: 统计指定员工某年各类型缺勤的次数

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `/api/absence-record/stats-by-type`
- **权限**: 🔐 ADMIN

**请求参数 (Params)**

| Key        | Value示例 | Description               |
| ---------- | --------- | ------------------------- |
| employeeId | 1         | 员工ID                    |
| year       | 2025      | 年份，默认当前年份 (可选) |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "absenceType": "LATE",
      "count": 2
    },
    {
      "absenceType": "EARLY",
      "count": 0
    },
    {
      "absenceType": "ABSENT",
      "count": 0
    },
    {
      "absenceType": "OTHER",
      "count": 0
    }
  ]
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景              | Params                 | 预期结果                     |
| ---------- | --------------------- | ---------------------- | ---------------------------- |
| TC-5.8-001 | 查询员工1的2025年统计 | employeeId=1&year=2025 | 200，返回员工1各类型缺勤次数 |
| TC-5.8-002 | 查询员工3当前年份统计 | employeeId=3           | 200，返回员工3当前年度统计   |
| TC-5.8-100 | 不存在的员工 | employeeId=99999&year=2025 | 200，各类型 count 均为 0 |
| TC-5.8-200 | employeeId 缺失 | 不传 employeeId | 400 或业务异常，提示参数缺失 |
| TC-5.8-201 | employeeId 非数字 | employeeId=abc | 400，参数类型错误 |
| TC-5.8-900 | 权限测试（Employee） | employeeId=1&year=2025，Token 覆盖为 `{{employeeToken}}` | HTTP 403 |

**各测试用例 Bulk Edit 参数**

```
// TC-5.8-001 查询员工1在2025年各类型缺勤统计
employeeId:1
year:2025
```

```
// TC-5.8-002 查询员工3当前年份（不填year，使用默认值）
employeeId:3
//year:2025
```

```
// TC-5.8-100 不存在的员工
employeeId:99999
year:2025
```

```
// TC-5.8-200 employeeId 缺失（不传 employeeId，直接发送）
year:2025
```

```
// TC-5.8-201 employeeId 非数字
employeeId:abc
year:2025
```

```
// TC-5.8-900 权限测试（Authorization 覆盖为 {{employeeToken}}）
employeeId:1
year:2025
```

**业务规则**

1. 按缺勤类型分组统计次数
2. 不传year参数时统计当前年份
3. 返回所有类型，即使次数为0

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员查看某员工的缺勤详情页面时加载，用于展示缺勤类型分布饼图/柱状图 |
| **请求构造** | employeeId 从当前查看的员工记录获取；year 从年份选择器获取，不传则默认当前年 |
| **响应处理** | 成功：`data` 数组渲染为饼图或柱状图；所有类型 count=0 时显示“该员工本年无缺勤记录” |
| **注意事项** | absenceType 枚举值映射为中文图例；始终返回 4 种类型（含 count=0 的），前端无需补全 |

**接口备注与改进建议**

- **已知限制**：只能按年统计，不支持自定义日期范围
- **潜在改进**：可增加按月统计选项；可缓存历史年份数据
- **前后端约定**：返回数组始终包含 LATE/EARLY/ABSENT/OTHER 四种类型；year 不传时默认当前年

---

### 5.9 部门缺勤排行 🔐 

**功能描述**: 统计各部门的缺勤次数并排序，用于考核

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `/api/absence-record/department-ranking`
- **权限**: 🔐 ADMIN

**请求参数 (Params)**

| Key   | Value示例 | Description               |
| ----- | --------- | ------------------------- |
| year  | 2025      | 年份，默认当前年份 (可选) |
| limit | 5         | 返回数量，默认10 (可选)   |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "department": "客户服务部",
      "count": 3,
      "lateCount": 2,
      "earlyCount": 1,
      "absentCount": 0,
      "otherCount": 0
    },
    {
      "department": "技术部",
      "count": 2,
      "lateCount": 1,
      "earlyCount": 0,
      "absentCount": 1,
      "otherCount": 0
    }
  ]
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景            | Params            | 预期结果                    |
| ---------- | ------------------- | ----------------- | --------------------------- |
| TC-5.9-001 | 查询2025年前5名部门 | year=2025&limit=5 | 200，返回缺勤最多的5个部门  |
| TC-5.9-002 | 使用默认参数        | 不传任何参数      | 200，返回当前年度前10个部门 |
| TC-5.9-003 | 只指定年份          | year=2025         | 200，返回2025年前10个部门   |
| TC-5.9-100 | limit=1 边界值 | year=2025&limit=1 | 200，只返回1个部门 |
| TC-5.9-101 | 无数据年份 | year=2000 | 200，data 为空数组 |
| TC-5.9-200 | limit=0 | year=2025&limit=0 | 200，data 为空数组或业务异常 |
| TC-5.9-201 | limit 为负数 | year=2025&limit=-1 | 业务异常或空结果 |
| TC-5.9-900 | 权限测试（Employee） | year=2025&limit=5，Token 覆盖为 `{{employeeToken}}` | HTTP 403 |

**各测试用例 Bulk Edit 参数**

```
// TC-5.9-001 查询2025年前5名部门缺勤排行
year:2025
limit:5
```

```
// TC-5.9-002 使用默认参数（不传任何参数，直接发送）
```

```
// TC-5.9-003 只指定年份
year:2025
```

```
// TC-5.9-100 limit=1 边界值
year:2025
limit:1
```

```
// TC-5.9-101 无数据年份
year:2000
```

```
// TC-5.9-200 limit=0
year:2025
limit:0
```

```
// TC-5.9-201 limit 为负数
year:2025
limit:-1
```

```
// TC-5.9-900 权限测试（Authorization 覆盖为 {{employeeToken}}）
year:2025
limit:5
```

**业务规则**

1. 按缺勤总次数降序排列
2. 统计各类型缺勤的具体次数
3. 用于部门考勤考核
4. 默认返回前10个部门

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 管理员在「考勤统计」页面加载部门缺勤排行榜图表时 |
| **请求构造** | year 从年份选择器获取，不传则默认当前年；limit 从「显示数量」下拉框获取，默认10 |
| **响应处理** | 成功：`data` 数组渲染为横向柱状图（部门名为Y轴，缺勤次数为X轴）；空数据时显示“该年度无缺勤记录” |
| **注意事项** | limit 参数控制返回数量，前端可提供 Top5/Top10 切换；图表可用堆叠柱状图展示各类型分布 |

**接口备注与改进建议**

- **已知限制**：只能按年统计，不支持按季度/月份统计
- **潜在改进**：可增加缓存，排行榜数据变化不频繁；可增加按月统计选项
- **前后端约定**：year 不传默认当前年；limit 不传默认10；返回按 count 降序排列

---

### 5.10 分页查询我的缺勤记录 👤

**功能描述**: 员工分页查询自己的缺勤记录（员工 ID 从 JWT Token 自动提取，支持按类型筛选）

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `/api/absence-record/my-page`
- **权限**: 👤 EMPLOYEE

**请求参数 (Params)**

| Key         | Value示例 | 必填 | 验证规则          | Description                        |
| ----------- | --------- | ---- | ----------------- | ---------------------------------- |
| pageNum     | 1         | 否   | >= 1，默认 1      | 页码                               |
| pageSize    | 10        | 否   | 1 ~ 200，默认 10  | 每页条数                           |
| absenceType | LATE      | 否   | 枚举值            | 缺勤类型筛选 (LATE/EARLY/ABSENT/OTHER) |
| sortBy      | —         | 否   | —                 | 排序字段: id, absenceDate, absenceType, createTime。默认 absence_date DESC |
| sortOrder   | desc      | 否   | —                 | 排序方向: asc / desc               |

> **安全说明**：`employeeId` 从 JWT Token 自动提取，接口不接受客户端传参，杜绝越权查询。

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "total": 15,
    "list": [
      {
        "id": 1,
        "employeeId": 5,
        "employeeName": "张三",
        "absenceDate": "2025-10-10",
        "absenceType": "LATE",
        "reason": "交通拥堵",
        "remark": null
      }
    ],
    "pageNum": 1,
    "pageSize": 10,
    "pages": 2,
    "isFirstPage": true,
    "isLastPage": false
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 边界测试 - pageSize 超上限
var res = pm.response.json();
pm.test("HTTP状态码", function () { pm.expect(pm.response.code).to.be.oneOf([200, 400]); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号    | 测试场景              | Params                        | 预期结果                                     |
| ----------- | --------------------- | ----------------------------- | -------------------------------------------- |
| TC-5.10-001 | 默认参数分页查询      | 不传参数                      | 200，返回第1页，pageSize=10                  |
| TC-5.10-002 | 指定页码和每页条数    | pageNum=2&pageSize=5          | 200，返回第2页，每页5条                      |
| TC-5.10-003 | 按类型筛选            | absenceType=LATE              | 200，list 中所有记录 absenceType 均为 LATE   |
| TC-5.10-004 | 组合筛选 + 分页       | pageNum=1&pageSize=5&absenceType=EARLY | 200，返回筛选后的分页结果          |
| TC-5.10-100 | pageNum=0 边界        | pageNum=0                     | 400 或业务异常，pageNum 必须 >= 1            |
| TC-5.10-101 | pageSize=201 超上限   | pageSize=201                  | 400 或业务异常，pageSize 不能超过 200        |
| TC-5.10-200 | pageNum 为非数字      | pageNum=abc                   | 400，参数类型错误                            |
| TC-5.10-900 | 权限测试（Admin）     | Token 覆盖为 `{{adminToken}}` | HTTP 403                                     |

**各测试用例 Bulk Edit 参数**

```
// TC-5.10-001 默认参数分页查询（不传参数，直接发送）
```

```
// TC-5.10-002 指定页码和每页条数
pageNum:2
pageSize:5
```

```
// TC-5.10-003 按类型筛选
absenceType:LATE
```

```
// TC-5.10-004 组合筛选 + 分页
pageNum:1
pageSize:5
absenceType:EARLY
```

```
// TC-5.10-100 pageNum=0 边界
pageNum:0
pageSize:10
```

```
// TC-5.10-101 pageSize=201 超上限
pageNum:1
pageSize:201
```

```
// TC-5.10-200 pageNum 为非数字
pageNum:abc
pageSize:10
```

```
// TC-5.10-900 权限测试（Authorization 覆盖为 {{adminToken}}）
pageNum:1
pageSize:10
```

**业务规则**

1. employeeId 从 JWT Token 自动提取，不接受客户端传参
2. 返回 PageInfo 分页结构，包含 total / pages / isFirstPage / isLastPage
3. absenceType 筛选可选，不传则返回所有类型
4. 结果按 absenceDate 降序排列（最新记录在前）

**前端集成说明**

| 场景 | 说明 |
|------|------|
| **调用时机** | 员工在「我的考勤」页面加载缺勤记录列表时 |
| **请求构造** | pageNum/pageSize 由分页组件自动维护；absenceType 从类型下拉框获取，"全部"时不传 |
| **响应处理** | 成功：`data.list` 渲染表格，`data.total` 绑定分页组件总条数；空数据时显示"暂无缺勤记录" |
| **注意事项** | 该接口替代 5.6 `/my-list` 用于列表页面展示；`/my-list` 仅用于导出等全量场景 |

**接口备注与改进建议**

- **与 5.6 的关系**：5.6 `/my-list` 返回全量列表，适用于导出场景；5.10 `/my-page` 返回分页数据，适用于列表页面展示
- **潜在改进**：可增加日期范围筛选参数（startDate / endDate）
- **前后端约定**：employeeId 由后端从 Token 提取，前端无需传递；pageNum 默认 1，pageSize 默认 10

## 六、通知管理模块 (NotificationController)

**Controller文件**: `com.example.controller.NotificationController`  
**模块说明**: 管理员发送系统通知，用户查看和管理自己的通知  
**权限说明**: 

- 🔐 管理员：发送通知（全员、指定用户、指定角色）
- 📖 所有用户：查看、标记已读、删除自己的通知

---

### 6.1 发送通知 🔐 

**功能描述**: 管理员发送通知（支持发送给所有人或指定对象）

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/notification/send`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN

**请求Body参数 (raw JSON)**

| Key        | Value示例          | Description                                                  |
| ---------- | ------------------ | ------------------------------------------------------------ |
| title      | 系统维护通知       | 通知标题，**必填**                                           |
| content    | 系统将于本周六维护 | 通知内容，**必填**                                           |
| type       | SYSTEM             | 通知类型（可选，不传默认 `SYSTEM`，后端枚举校验）            |
| targetType | ALL                | 目标类型（**必填**，见下方说明）                             |
| targetId   | 1                  | 目标用户ID，**targetType=PERSONAL时必填** (可选)             |
| targetRole | EMPLOYEE           | 目标角色，**targetType=PERSONAL时必填**：`EMPLOYEE`（指定员工）/ `ADMIN`（指定管理员），用于区分不同表中相同ID |
| priority   | NORMAL             | 优先级：HIGH/NORMAL/LOW（可选，不传默认 `NORMAL`）           |

**通知类型说明 (type)**

`type` 字段后端做**枚举校验**，**仅允许以下值**，不传时默认 `SYSTEM`，传入非法值返回错误：

- `SYSTEM` - 系统通知（如维护公告、安全提醒）
- `COURSE` - 培训通知（如课程开始提醒、成绩通知）
- `LEAVE` - 请假通知（如审批结果通知）
- `ABSENCE` - 缺勤通知（如迟到/旷工记录提醒）
- `OTHER` - 其他

**目标类型说明 (targetType)**

> ⚠️ **重要设计说明 - isRead 的限制**
>
> 当前系统每条通知在数据库中**只有一行记录**，`is_read` 字段为该行唯一状态。
>
> - `targetType=PERSONAL`：通知专属一个人，标记已读仅影响该用户，行为**正确**。
> - `targetType=ALL/EMPLOYEE/ADMIN`：广播类通知只有一行，**任何一个用户调用 mark-read 后，所有用户查到该通知都会显示为已读**，这是当前系统的已知设计限制。
> - 如需前端实现"用户自己看完才变已读"的效果，只能对 `PERSONAL` 类型通知有意义；广播通知建议前端不依赖 `is_read` 做个人已读管理。

| targetType 值 | 含义                          | 支持多个目标？                   |
| ------------- | ----------------------------- | -------------------------------- |
| `ALL`         | 所有人（管理员+员工）         | -                                |
| `EMPLOYEE`    | 所有员工                      | -                                |
| `ADMIN`       | 所有管理员                    | -                                |
| `PERSONAL`    | 指定单个用户（需填 targetId） | ❌ 仅单个用户，不支持同时指定多人 |

**优先级说明 (priority)**

- `HIGH` - 高优先级（重要通知）
- `NORMAL` - 普通（默认）
- `LOW` - 低优先级

**返回数据结构**

```json
{
  "code": 200,
  "msg": "通知发送成功",
  "data": {
    "id": 9
  }
}
```

> 💡 **返回结构说明**：`data.id` 为新创建通知的主键 ID，前端可在创建成功后使用该 ID 进行后续操作（如跳转详情）。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
pm.test("返回新通知ID", () => pm.expect(res.data.id).to.be.a("number"));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                               | Body关键字段                                                 | 预期结果                                                     |
| ---------- | -------------------------------------- | ------------------------------------------------------------ | ------------------------------------------------------------ |
| TC-6.1-001 | 发送全员系统通知                       | targetType=ALL, type=SYSTEM, priority=HIGH                   | 200，通知发送成功，senderId自动为当前管理员ID                |
| TC-6.1-002 | 发送给所有员工                         | targetType=EMPLOYEE, type=COURSE                             | 200，通知发送成功                                            |
| TC-6.1-003 | 发送给所有管理员                       | targetType=ADMIN, type=SYSTEM                                | 200，通知发送成功                                            |
| TC-6.1-004 | 发送给指定单个用户                     | targetType=PERSONAL, targetId=1, targetRole=EMPLOYEE         | 200，通知发送成功                                            |
| TC-6.1-005 | 发送缺勤提醒通知                       | type=ABSENCE, targetType=PERSONAL, targetId=8, targetRole=EMPLOYEE | 200，通知发送成功                                            |
| TC-6.1-006 | 发送请假审批结果通知                   | type=LEAVE, targetType=PERSONAL, targetId=3, targetRole=EMPLOYEE | 200，通知发送成功                                            |
| TC-6.1-007 | 发送低优先级通知                       | priority=LOW, targetType=ALL                                 | 200，通知发送成功                                            |
| TC-6.1-008 | 最小必填项（title+content+targetType） | 只传title/content/targetType，其余可选字段全不传             | 200，通知发送成功（type默认SYSTEM，priority默认NORMAL）      |
| TC-6.1-101 | PERSONAL类型未填targetId               | targetType=PERSONAL，无targetId                              | 错误，PERSONAL类型通知必须指定targetId                       |
| TC-6.1-102 | PERSONAL类型未填targetRole             | targetType=PERSONAL, targetId=1，无targetRole                | 错误，PERSONAL类型通知必须同时指定targetId和targetRole       |
| TC-6.1-201 | title为空                              | 不传title字段                                                | 错误，通知标题不能为空                                       |
| TC-6.1-202 | content为空                            | 不传content字段                                              | 错误，通知内容不能为空                                       |
| TC-6.1-203 | targetType为空                         | 不传targetType字段                                           | 错误，目标类型不能为空                                       |
| TC-6.1-204 | type传入非法值                         | type=INVALID                                                 | 错误，通知类型不正确，仅允许：SYSTEM/COURSE/LEAVE/ABSENCE/OTHER |
| TC-6.1-901 | employee权限访问                       | 主请求使用employeeToken；同时验证adminToken应200、superAdminToken应200 | employee：403权限不足；admin：200成功；superAdmin：200成功   |

**各测试用例 Body**

```json
// TC-6.1-001 发送全员系统通知（senderId/senderName 无需传，后端从JWT自动填充）
{
  "title": "系统维护通知",
  "content": "系统将于本周六凌晨2点进行例行维护，请提前保存工作。",
  "type": "SYSTEM",
  "targetType": "ALL",
  "priority": "HIGH"
}
```

```json
// TC-6.1-002 发送给所有员工的培训通知
{
  "title": "新培训课程上线通知",
  "content": "《金融合规操作规程》新课程已上线，请全体员工于本月内完成学习。",
  "type": "COURSE",
  "targetType": "EMPLOYEE",
  "priority": "NORMAL"
}
```

```json
// TC-6.1-003 发送给所有管理员的系统通知
{
  "title": "管理员操作日志审计提醒",
  "content": "请各管理员于本周五前完成操作日志自查并提交报告。",
  "type": "SYSTEM",
  "targetType": "ADMIN",
  "priority": "HIGH"
}
```

```json
// TC-6.1-004 发送给指定单个用户（员工 userId=1，李明）
{
  "title": "个人培训提醒",
  "content": "您报名的《客户服务技巧》课程将于下周一开始，请做好准备。",
  "type": "COURSE",
  "targetType": "PERSONAL",
  "targetId": 1,
  "targetRole": "EMPLOYEE",
  "priority": "NORMAL"
}
```

```json
// TC-6.1-005 发送缺勤提醒通知（员工8，吴静）
{
  "title": "缺勤记录提醒",
  "content": "您于2025-10-26存在迟到记录，请注意遵守工作纪律。",
  "type": "ABSENCE",
  "targetType": "PERSONAL",
  "targetId": 8,
  "targetRole": "EMPLOYEE",
  "priority": "NORMAL"
}
```

```json
// TC-6.1-006 发送请假审批结果通知（员工3）
{
  "title": "请假申请审批结果",
  "content": "您提交的请假申请（2025-10-28 至 2025-10-29）已审批通过，祝您早日康复。",
  "type": "LEAVE",
  "targetType": "PERSONAL",
  "targetId": 3,
  "targetRole": "EMPLOYEE",
  "priority": "NORMAL"
}
```

```json
// TC-6.1-007 发送低优先级通知
{
  "title": "系统例行维护完成通知",
  "content": "本次例行维护已完成，系统恢复正常使用。",
  "type": "SYSTEM",
  "targetType": "ALL",
  "priority": "LOW"
}
```

```json
// TC-6.1-008 最小必填项（title+content+targetType，type/priority均使用默认值）
{
  "title": "最简通知测试",
  "content": "这是一条仅包含必填字段的通知，type默认SYSTEM，priority默认NORMAL。",
  "targetType": "ALL"
}
```

```json
// TC-6.1-101 PERSONAL类型但未填targetId（边界：targetType=PERSONAL却没有targetId）
{
  "title": "指定用户但无targetId",
  "content": "测试targetType=PERSONAL却不传targetId的行为。",
  "targetType": "PERSONAL"
}
```

```json
// TC-6.1-102 PERSONAL类型有targetId但未填targetRole（边界：无法区分admin/employee同ID）
{
  "title": "指定用户但无targetRole",
  "content": "测试targetType=PERSONAL传了targetId却不传targetRole的行为。",
  "targetType": "PERSONAL",
  "targetId": 1
}
```

```json
// TC-6.1-201 title为空（缺少必填字段）
{
  "content": "这条通知缺少title字段。",
  "targetType": "ALL"
}
```

```json
// TC-6.1-202 content为空（缺少必填字段）
{
  "title": "缺少content字段测试",
  "targetType": "ALL"
}
```

```json
// TC-6.1-203 targetType为空（验证后端校验）
{
  "title": "缺失targetType测试",
  "content": "不传targetType，验证后端是否报错。"
}
```

```json
// TC-6.1-204 type传入非法值（验证后端枚举校验）
{
  "title": "非法类型测试",
  "content": "测试传入非法type值是否被拒绝。",
  "type": "INVALID",
  "targetType": "ALL"
}
```

```json
// TC-6.1-901 employee权限访问（验证403）——主请求使用 employeeToken
// Authorization: Bearer {{employeeToken}}
{
  "title": "权限测试通知",
  "content": "此请求用于验证employee无法发送通知（应返回403）。",
  "targetType": "ALL"
}
```

**业务规则**

1. `title` 和 `content` 为必填，任一为空后端返回错误
2. `targetType` 为必填，后端枚举校验仅允许 `ALL/EMPLOYEE/ADMIN/PERSONAL`
3. `targetType=PERSONAL` 时必须**同时填写** `targetId`（单个用户ID）**和** `targetRole`（`EMPLOYEE` 或 `ADMIN`），**后端会校验若不传返错误**；`targetRole` 用于区分 admin 表与 employee 表中相同 ID 的不同用户，缺少任一字段均返回错误。不支持同时指定多个用户；若需通知多人，需多次调用或改用 EMPLOYEE/ADMIN/ALL
4. `type` 后端做枚举校验，仅允许 `SYSTEM/COURSE/LEAVE/ABSENCE/OTHER`，不传时默认 `SYSTEM`
5. `priority` 后端做枚举校验，仅允许 `HIGH/NORMAL/LOW`，不传时默认 `NORMAL`
6. `senderId` 和 `senderName` **由后端从 JWT Token 自动提取并强制覆盖**，客户端无需传递，传入将被忽略，防止冒充他人身份发送通知
7. 发送后通知状态默认为未读（`is_read=0`）
8. ⚠️ **isRead 设计限制**：广播类通知（ALL/EMPLOYEE/ADMIN）数据库只存一行，mark-read 操作会全局影响所有用户的已读状态；仅 PERSONAL 类型通知的 isRead 对单个用户有意义

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 管理员在通知管理页面填写标题/内容/目标类型后，点击"发送通知"按钮触发 |
| **请求构造** | title/content/type/targetType/priority 来自表单；targetId 来自用户选择器选中的单个用户 ID；`senderId`/`senderName` 无需传入 |
| **响应处理** | 成功（code=200）：ElMessage.success("通知已发送")，并刷新 6.3 通知列表；失败：展示后端返回的 msg 错误提示 |
| **注意事项** | 不要在请求体中传入 `senderId`/`senderName`（后端强制忽略并从 JWT 覆盖）；targetType=PERSONAL 时需展示用户选择器；type/priority 的枚举值需在前端维护中文映射表 |

**接口备注与改进建议**

- **已知限制**：PERSONAL 类型每次只能发给一个用户，若需通知多人须多次调用；广播类通知（ALL/EMPLOYEE/ADMIN）isRead 状态全局共享，任意用户标记已读后所有人均显示已读
- **潜在改进**：引入通知-用户关联表（`notification_user`）替代当前单行广播设计，实现每个用户独立的已读状态；支持 PERSONAL_BATCH 模式一次发送给多个指定用户
- **前后端约定**：type 枚举映射：SYSTEM→"系统通知"、COURSE→"培训通知"、LEAVE→"请假通知"、ABSENCE→"缺勤通知"、OTHER→"其他"；priority 枚举映射：HIGH→"高"、NORMAL→"普通"、LOW→"低"

---

### 6.2 分页查询我的通知 📖 

**功能描述**: 用户分页查询自己的通知

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/notification/my-page`
- **权限**: 📖 ALL

**请求参数 (Params)**

| Key      | Value示例 | Description                                                  |
| -------- | --------- | ------------------------------------------------------------ |
| pageNum  | 1         | 页码，从1开始（可选，默认1）                                 |
| pageSize | 10        | 每页条数（可选，默认10）                                     |
| isRead   | 0         | 按已读状态筛选：0=未读，1（或非0）=已读（is_read 计数器， 1 均为已读）（可选，不传返回全部） |
| type     | COURSE    | 按通知类型筛选：SYSTEM/COURSE/LEAVE/ABSENCE/OTHER（可选）    |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "total": 5,
    "list": [
      {
        "id": 1,
        "title": "个人培训提醒",
        "content": "您报名的《客户服务技巧》课程将于下周开始",
        "type": "COURSE",
        "senderId": 2,
        "senderName": "张三",
        "targetType": "PERSONAL",
        "targetId": 1,
        "targetRole": "EMPLOYEE",
        "isRead": 0,
        "priority": "NORMAL",
        "createTime": "2026-02-25T12:21:00.000+00:00",
        "updateTime": "2026-02-25T12:21:00.000+00:00"
      }
    ],
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  }
}
```

> 💡 **返回结构说明**：`list` 中每条通知包含完整字段（`senderName` 显示发送者真实姓名，`targetType/targetId/targetRole` 标明通知范围；PERSONAL通知 `targetRole` 为 `EMPLOYEE` 或 `ADMIN`，广播类通知为 `null`），前端可直接渲染。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                                | Params                                    | 预期结果                                                |
| ---------- | --------------------------------------- | ----------------------------------------- | ------------------------------------------------------- |
| TC-6.2-001 | 查询全部通知（用employeeToken，不筛选） | pageNum=1&pageSize=10                     | 200，返回当前登录员工可见的所有通知，total≥0            |
| TC-6.2-002 | 只看未读通知                            | pageNum=1&pageSize=10&isRead=0            | 200，list中所有记录isRead=0                             |
| TC-6.2-003 | 只看已读通知                            | pageNum=1&pageSize=10&isRead=1            | 200，list中所有记录isRead≥1                             |
| TC-6.2-004 | 按type筛选培训通知                      | pageNum=1&pageSize=10&type=COURSE         | 200，list中所有记录type=COURSE                          |
| TC-6.2-005 | 组合筛选（未读+COURSE类型）             | isRead=0&type=COURSE                      | 200，返回未读的课程类通知                               |
| TC-6.2-006 | 管理员查询自己的通知（用adminToken）    | pageNum=1&pageSize=10                     | 200，返回管理员通知（包含ALL+ADMIN类型）                |
| TC-6.2-007 | 小pageSize分页验证                      | pageNum=1&pageSize=2                      | 200，list长度≤2，pages正确计算                          |
| TC-6.2-008 | pageNum超出总页数                       | pageNum=999&pageSize=10                   | 200，list为空数组，total不变                            |
| TC-6.2-901 | 越权防护验证                            | pageNum=1，分别用employeeToken/adminToken | 200，两者返回的通知内容不同；无法通过参数指定他人userId |
| TC-6.2-100 | pageNum=0（边界：低于@Min(1)）          | pageNum=0&pageSize=10                     | 错误，pageNum必须大于等于1                              |
| TC-6.2-200 | pageSize=0（边界：低于@Min(1)）         | pageNum=1&pageSize=0                      | 错误，pageSize必须大于等于1                             |
| TC-6.2-201 | pageSize=999（边界：超过@Max(200)）     | pageNum=1&pageSize=999                    | 错误，pageSize不能超过200                               |

**各测试用例 Bulk Edit 参数**

```
// TC-6.2-001 查询当前用户全部通知（无筛选）
pageNum:1
pageSize:10
```

```
// TC-6.2-002 只看未读通知
pageNum:1
pageSize:10
isRead:0
```

```
// TC-6.2-003 只看已读通知
pageNum:1
pageSize:10
isRead:1
```

```
// TC-6.2-004 按type筛选培训通知
pageNum:1
pageSize:10
type:COURSE
```

```
// TC-6.2-005 组合筛选：未读+COURSE类型
isRead:0
type:COURSE
```

```
// TC-6.2-006 使用adminToken查询管理员自己的通知
pageNum:1
pageSize:10
```

```
// TC-6.2-007 小pageSize=2验证分页能力
pageNum:1
pageSize:2
```

```
// TC-6.2-008 pageNum超出总页数范围（验证返回空列表不报错）
pageNum:999
pageSize:10
```

```
// TC-6.2-100 pageNum=0（@Min(1)校验）
pageNum:0
pageSize:10
```

```
// TC-6.2-200 pageSize=0（@Min(1)校验）
pageNum:1
pageSize:0
```

```
// TC-6.2-201 pageSize=999（@Max(200)校验）
pageNum:1
pageSize:999
```

**业务规则**

1. 支持分页查询，pageNum/pageSize 均有默认值（1/10）
2. userId 和 role **从 JWT Token 自动提取**，无需传参，传入任何 userId/role 参数均被忽略
3. 返回当前登录用户可见的通知：PERSONAL（targetId=当前userId）+ 与角色匹配的广播通知（ALL/EMPLOYEE或ADMIN）
4. 支持可选筛选：`isRead`（0/1精确匹配）、`type`（精确匹配），多条件同时生效（AND关系）
5. 返回数据包含 total、list、pageNum、pageSize、pages 字段，每条通知含完整字段（senderName、targetType等）
6. 未读通知优先显示（`is_read ASC`），同读取状态按优先级降序、创建时间倒序排列
7. pageNum 超出总页数时返回空列表，不报错

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 用户进入"我的通知"页面时（mounted）；切换分页页码/pageSize 时；切换 isRead/type 筛选条件时 |
| **请求构造** | pageNum/pageSize 来自 el-pagination 组件；isRead/type 来自下拉筛选框选中值；不传 userId（后端从 JWT 自动提取） |
| **响应处理** | 成功：更新通知列表 + 更新 el-pagination 的 total；失败：ElMessage.error(json.msg)；列表为空时展示"暂无通知"占位图 |
| **注意事项** | 禁止向 Params 传入 userId 或 role 参数（传入无效，后端忽略）；isRead 筛选为精确匹配（0/1），前端"全部/未读/已读"三态切换时，"全部"不传此参数 |

**接口备注与改进建议**

- **已知限制**：广播通知（ALL/EMPLOYEE/ADMIN）isRead 状态全局共享，当前设计下员工无法真正独立管理自己的已读状态；无法按 createTime 时间范围筛选
- **潜在改进**：引入通知-用户关联表后，此接口的 isRead 筛选才能真正精确到当前用户；增加 startTime/endTime 参数支持时间范围查询
- **前后端约定**：createTime 格式为 `"yyyy-MM-dd HH:mm:ss"`，前端负责格式化展示；isRead=0 显示"未读"（可加红点角标），isRead≥1 显示"已读"

---

### 6.3 分页查询所有通知 🔐

**功能描述**: 管理员分页查询系统所有通知，支持多维度可选筛选

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/notification/page`
- **权限**: 🔐 ADMIN

**请求参数 (Params)**

| Key        | Value示例  | Description                                                  |
| ---------- | ---------- | ------------------------------------------------------------ |
| pageNum    | 1          | 页码，从1开始（可选，默认1）                                 |
| pageSize   | 10         | 每页条数（可选，默认10）                                     |
| type       | SYSTEM     | 按通知类型精确筛选：SYSTEM/COURSE/LEAVE/ABSENCE/OTHER（可选） |
| targetType | PERSONAL   | 按目标类型精确筛选：ALL/EMPLOYEE/ADMIN/PERSONAL（可选）      |
| priority   | HIGH       | 按优先级精确筛选：HIGH/NORMAL/LOW（可选）                    |
| isRead     | 0          | 按已读状态筛选：0=未读，1（或非0）=已读（is_read 计数器， 1 均为已读）（可选） |
| title      | 维护       | 通知标题关键字模糊搜索（LIKE，可选）                         |
| senderName | 系统管理员 | 发送者姓名关键字模糊搜索（LIKE，可选）                       |
| sortBy     | —          | 排序字段: id, createTime, priority, type。默认 create_time DESC |
| sortOrder  | desc       | 排序方向: asc / desc                                         |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "total": 10,
    "list": [
      {
        "id": 3,
        "title": "全员通知测试",
        "content": "这是一条全员通知。",
        "type": "SYSTEM",
        "senderId": 1,
        "senderName": "张三",
        "targetType": "ALL",
        "targetId": null,
        "targetRole": null,
        "isRead": 0,
        "priority": "NORMAL",
        "createTime": "2026-02-25T12:58:10.000+00:00",
        "updateTime": "2026-02-25T12:58:10.000+00:00"
      }
    ],
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  }
}
```

> 💡 **返回结构说明**：管理员视图包含完整字段，`senderId/senderName` 由JWT自动填充可用于审计溯源，`targetId/targetRole` 在 PERSONAL 类型通知中标明目标用户ID和角色（广播类为 `null`）。**⚠️ 注意**：普通管理员（isSuper=0）不可见其他管理员的 PERSONAL 通知，由 JWT 自动限制；超级管理员（isSuper=1）可见全部通知。

**测试用例表**

| 用例编号   | 测试场景                                       | Params                                     | 预期结果                                                     |
| ---------- | ---------------------------------------------- | ------------------------------------------ | ------------------------------------------------------------ |
| TC-6.3-001 | 查询所有通知（无筛选）                         | pageNum=1&pageSize=10                      | 200，返回所有通知，每条包含完整字段（含senderId/senderName/targetId） |
| TC-6.3-002 | 查询第二页                                     | pageNum=2&pageSize=5                       | 200，返回第二页数据                                          |
| TC-6.3-003 | 按type筛选系统通知                             | type=SYSTEM                                | 200，list中所有记录type均为SYSTEM                            |
| TC-6.3-004 | 按targetType筛选个人通知                       | targetType=PERSONAL                        | 200，list中所有记录targetType均为PERSONAL，且每条均含 `targetRole` 字段 |
| TC-6.3-005 | 按优先级筛选                                   | priority=HIGH                              | 200，list中所有记录priority均为HIGH                          |
| TC-6.3-006 | 筛选未读通知                                   | isRead=0                                   | 200，list中所有记录isRead均为0                               |
| TC-6.3-007 | 标题关键字搜索                                 | title=维护                                 | 200，list中所有记录title包含"维护"                           |
| TC-6.3-008 | 多条件组合筛选                                 | type=SYSTEM&isRead=0&priority=HIGH         | 200，返回高优先级未读系统通知（AND关系）                     |
| TC-6.3-009 | 普通管理员不可见其他管理员PERSONAL通知         | 用 adminToken（id=2），targetType=PERSONAL | 200，列表中可见 id=301（自己），**不应出现** id=300/302/303（其他管理员PERSONAL） |
| TC-6.3-010 | 超级管理员可见全部通知（含其他管理员PERSONAL） | 用 superAdminToken，targetType=PERSONAL    | 200，列表中可见 id=300/301/302/303（四位管理员个人通知）及所有员工PERSONAL通知 |
| TC-6.3-011 | 按 senderName 关键字模糊搜索                   | senderName=系统                            | 200，list中所有记录 senderName 均包含"系统"（如"系统管理员"） |
| TC-6.3-012 | senderName 与 title 组合筛选                   | senderName=超级&title=管理                 | 200，返回 senderName 含"超级"且 title 含"活动"的通知（AND关系，结果可为空） |
| TC-6.3-901 | employee权限访问                               | 使用employeeToken                          | 403，权限不足                                                |
| TC-6.3-100 | pageNum=0（边界：低于@Min(1)）                 | pageNum=0&pageSize=10                      | 错误，pageNum必须大于等于1                                   |
| TC-6.3-200 | pageSize=0（边界：低于@Min(1)）                | pageNum=1&pageSize=0                       | 错误，pageSize必须大于等于1                                  |
| TC-6.3-201 | pageSize=999（边界：超过@Max(200)）            | pageNum=1&pageSize=999                     | 错误，pageSize不能超过200                                    |

**各测试用例 Bulk Edit 参数**

```
// TC-6.3-001 查询所有通知（第一页，无筛选）
pageNum:1
pageSize:10
```

```
// TC-6.3-002 查询第二页
pageNum:2
pageSize:5
```

```
// TC-6.3-003 按type筛选
pageNum:1
pageSize:10
type:SYSTEM
```

```
// TC-6.3-004 按targetType筛选
pageNum:1
pageSize:10
targetType:PERSONAL
```

```
// TC-6.3-005 按优先级筛选
pageNum:1
pageSize:10
priority:HIGH
```

```
// TC-6.3-006 筛选未读
pageNum:1
pageSize:10
isRead:0
```

```
// TC-6.3-007 标题关键字模糊搜索
pageNum:1
pageSize:10
title:维护
```

```
// TC-6.3-008 多条件组合（高优先级未读系统通知）
pageNum:1
pageSize:10
type:SYSTEM
isRead:0
priority:HIGH
```

```
// TC-6.3-009 普通管理员（adminToken, id=2）筛选PERSONAL通知
// 验证：可见 id=301（自己），不可见 id=300/302/303（其他管理员）
// ⚠️ 切换Authorization为adminToken（非superAdmin）
pageNum:1
pageSize:20
targetType:PERSONAL
```

```
// TC-6.3-010 超级管理员（superAdminToken）筛选PERSONAL通知
// 验证：可见 id=300/301/302/303（四位管理员个人通知）及员工PERSONAL通知
// ⚠️ 切换Authorization为superAdminToken
pageNum:1
pageSize:20
targetType:PERSONAL
```

```
// TC-6.3-011 按 senderName 模糊搜索
pageNum:1
pageSize:10
senderName:系统
```

```
// TC-6.3-012 senderName + title 组合筛选
pageNum:1
pageSize:10
senderName:超级
title:管理
```

```
// TC-6.3-100 pageNum=0（@Min(1)校验）
pageNum:0
pageSize:10
```

```
// TC-6.3-200 pageSize=0（@Min(1)校验）
pageNum:1
pageSize:0
```

```
// TC-6.3-201 pageSize=999（@Max(200)校验）
pageNum:1
pageSize:999
```

**业务规则**

1. 管理员可以查看所有通知记录，支持以下可选筛选参数：`type`（精确匹配）、`targetType`（精确匹配）、`priority`（精确匹配）、`isRead`（0/1精确匹配）、`title`（LIKE模糊搜索）、`senderName`（LIKE模糊搜索）
2. 多个筛选条件同时生效（AND关系），不传则该维度不做过滤
3. 返回字段包含完整通知信息：`senderId/senderName`（发送者，由JWT自动填充，可用于审计）、`targetId/targetRole`（PERSONAL通知目标用户ID和角色，广播类为 `null`）
4. **⚠️ JWT自动隔离规则**：超级管理员（isSuper=1）可见**全部**通知；普通管理员（isSuper=0）自动过滤掉 `targetType=PERSONAL AND targetRole='ADMIN' AND targetId ≠ 自己ID` 的通知（即其他管理员的个人通知不可见）。此行为由后端基于JWT强制执行，无法通过前端参数绕过。
5. 默认排序：priority（HIGH>NORMAL>LOW）→ isRead（未读优先）→ createTime（新到旧）
6. 用于通知管理、审计和批量操作前的筛选

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 管理员进入"通知管理"后台页面时（mounted）；切换筛选条件或分页时；执行批量删除后刷新列表 |
| **请求构造** | pageNum/pageSize 来自 el-pagination；type/targetType/priority/isRead/title/senderName 来自筛选表单；Token 为 adminToken（仅管理员可访问） |
| **响应处理** | 成功：渲染完整通知表格（含 senderName/targetType/isRead 列），更新 el-pagination total；员工访问返回 403 时应跳转无权限页面 |
| **注意事项** | 此接口返回所有通知（包含所有用户的通知），与 6.2 不同；**普通管理员看不到其他管理员的PERSONAL通知**（由后端JWT自动隔离）；勾选通知进行批量删除时，将选中行的 id 收集传给 6.11；title/senderName 参数均为模糊搜索（LIKE），其余为精确匹配 |

**接口备注与改进建议**

- **已知限制**：无创建时间范围筛选；不支持导出
- **潜在改进**：增加 startTime、endTime 时间范围筛选参数；增加 Excel 导出接口（`GET /api/notification/export`）
- **前后端约定**：targetType 枚举映射：ALL→"全员"、EMPLOYEE→"所有员工"、ADMIN→"所有管理员"、PERSONAL→"指定用户"；管理员列表需展示 targetId 字段（PERSONAL 类型时为目标用户 ID）

---

### 6.4 查询通知详情 📖

**功能描述**: 根据ID查询通知详细信息（含所有权校验：员工只能查询属于自己的通知）

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/notification/{id}`
- **权限**: 📖 ALL（含所有权校验）

> 🔐 **所有权说明**：管理员可查询任意通知；员工只能查询以下三类通知：① `targetType=ALL`（全员广播）、② `targetType=EMPLOYEE`（员工广播）、③ `targetType=PERSONAL` 且 `targetId=自己uid` 且 `targetRole=EMPLOYEE`（属于自己的个人通知）。访问其他人的 PERSONAL 通知或管理员广播将返回 403。此校验由后端基于JWT强制执行。

**请求参数 (Path Variable)**

| Key  | Value示例 | Description |
| ---- | --------- | ----------- |
| id   | 1         | 通知ID      |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "id": 1,
    "title": "个人培训提醒",
    "content": "您报名的《客户服务技巧》课程将于下周开始，请做好准备。",
    "type": "COURSE",
    "senderId": 1,
    "senderName": "系统管理员",
    "targetType": "PERSONAL",
    "targetId": 1,
    "targetRole": "EMPLOYEE",
    "isRead": 0,
    "priority": "NORMAL",
    "createTime": "2025-10-25 10:00:00",
    "updateTime": "2025-10-25 10:00:00"
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                               | URL                   | Token                 | 预期结果                                                     |
| ---------- | -------------------------------------- | --------------------- | --------------------- | ------------------------------------------------------------ |
| TC-6.4-001 | 管理员查询全员ALL通知                  | /api/notification/1   | adminToken            | 200，返回通知详情（targetType=ALL）                          |
| TC-6.4-002 | 员工查询全员ALL通知（允许）            | /api/notification/1   | employeeToken         | 200，员工可读全员广播                                        |
| TC-6.4-003 | 员工查询员工广播EMPLOYEE通知（允许）   | /api/notification/2   | employeeToken         | 200，员工可读员工广播                                        |
| TC-6.4-004 | 员工查询属于自己的PERSONAL通知（允许） | /api/notification/3   | employeeToken（E001） | 200，员工可读自己的个人通知（targetId=1=自己）               |
| TC-6.4-005 | 员工连问其他员工的PERSONAL通知（拒绝） | /api/notification/8   | employeeToken（E001） | 403，targetId=3非自己，应返回403                             |
| TC-6.4-006 | 员工访问管理员广播ADMIN通知（拒绝）    | /api/notification/10  | employeeToken         | 403，targetType=ADMIN非员工可见范围，应403                   |
| TC-6.4-007 | 员工访问PERSONAL+ADMIN通知（拒绝）     | /api/notification/300 | employeeToken         | 403，targetType=PERSONAL但targetRole=ADMIN，员工不可见，应403 |
| TC-6.4-008 | 查询ABSENCE类型通知                    | /api/notification/9   | adminToken            | 200，返回缺勤提醒（type=ABSENCE，targetId=8）                |
| TC-6.4-201 | 查询不存在的通知                       | /api/notification/999 | adminToken            | 错误，通知不存在                                             |

**各测试用例 URL**

```
// TC-6.4-001 管理员查询ALL类型通知 id=1
GET {{baseUrl}}/api/notification/1

// TC-6.4-002 员工访问id=1（ALL全员广播，应200）
// ⚠️ 切换Authorization为employeeToken
GET {{baseUrl}}/api/notification/1

// TC-6.4-003 员工访问id=2（EMPLOYEE广播，应200）
// ⚠️ 切换Authorization为employeeToken
GET {{baseUrl}}/api/notification/2

// TC-6.4-004 员工访问id=3（属于E001的PERSONAL通知，应200）
// ⚠️ 切换Authorization为employeeToken（E001）
GET {{baseUrl}}/api/notification/3

// TC-6.4-005 员工访问id=8（属于E003的PERSONAL通知，E001访问应403）
// ⚠️ 切换Authorization为employeeToken（E001）
GET {{baseUrl}}/api/notification/8

// TC-6.4-006 员工访问id=10（ADMIN广播，员工不可见，应403）
// ⚠️ 切换Authorization为employeeToken
GET {{baseUrl}}/api/notification/10

// TC-6.4-007 员工访问id=300（PERSONAL+targetRole=ADMIN，员工不可见，应403）
// ⚠️ 切换Authorization为employeeToken
GET {{baseUrl}}/api/notification/300

// TC-6.4-008 管理员查询ABSENCE类型通知 id=9
GET {{baseUrl}}/api/notification/9

// TC-6.4-201 查询不存在的通知
GET {{baseUrl}}/api/notification/999
```

**业务规则**

1. 所有登录用户均可按ID查询通知详情，但员工受所有权校验限制
2. **员工可访问莴围**：①全员广播（targetType=ALL）、②员工广播（targetType=EMPLOYEE）、③属于自己的个人通知（targetType=PERSONAL 且 targetId=自己 uid 且 targetRole=EMPLOYEE）
3. 员工尝试访问其他员工/管理员的 PERSONAL 通知或 ADMIN 广播时，后端抛出 403 AccessDeniedException
4. 管理员（ADMIN/SUPER_ADMIN）不受所有权限制，可查询任意通知
5. 返回完整的通知字段信息（包括 type、targetType、targetId、targetRole、isRead等）
6. ID不存在时抛出异常

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 用户点击通知列表中某一条通知时打开详情弹窗/页面；进入详情后立即静默调用 6.7 mark-read 接口 |
| **请求构造** | 路径参数 id 来自列表项 `notification.id`；进入详情后合并调用 `PUT /api/notification/mark-read/{id}` |
| **响应处理** | 成功：渲染 title/content/type/senderName/createTime 等字段；调用 6.7 后本地更新列表中该条的 isRead 并刷新 6.5 未读计数；403（员工访问无权限通知）：ElMessage.error("没有查看此通知的权限") 并关闭弹窗；失败（404）：ElMessage.error("通知不存在") 并关闭弹窗 |
| **注意事项** | 建议将"查询详情"和"标记已读"合并为一个前端操作，避免遗漏已读标记；**员工端列表只展示属于自己的通知（由 6.2 selectPageByUser 保证），详情页同理不应出现越权的入口**；updateTime 字段可用于显示"最后更新于" |

**接口备注与改进建议**

- **已知限制**：员工所有权校验仅拒绝越权进入详情，并未将"标记已读"权限与"详情查看"权限统一管理（两者分别由 6.4 与 6.7 独立校验）
- **潜在改进**：将"查询详情"与"标记已读"合并为一个接口减少请求数；或在前端层面统一拦截（因 6.2 已过滤，员工列表不会出现越权入口）
- **前后端约定**：type 和 priority 枚举值需前端做中文映射；createTime 和 updateTime 格式为 `"yyyy-MM-dd HH:mm:ss"`

---

### 6.5 获取未读数量 📖 

**功能描述**: 获取当前登录用户的未读通知数量，用于导航栏红点显示

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/notification/unread-count`
- **权限**: 📖 ALL

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": 3
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                                  | Token         | 预期结果                          |
| ---------- | ----------------------------------------- | ------------- | --------------------------------- |
| TC-6.5-001 | 员工查询自己的未读数量（用employeeToken） | employeeToken | 200，返回员工未读数（整数，≥0）   |
| TC-6.5-002 | 管理员查询自己的未读数量（用adminToken）  | adminToken    | 200，返回管理员未读数（整数，≥0） |
| TC-6.5-003 | superAdmin查询未读数量                    | superAdminToken | 200，返回超级管理员未读数（整数，≥0） |
| TC-6.5-101 | 联动验证：标记已读后未读数减少            | employeeToken | 先记录当前未读数 N，执行 6.7 标记一条已读，再调本接口，返回值应 ≤ N |

**业务规则**

1. 统计当前登录用户可见的 is_read=0 的通知数量，返回值为整数
2. **userId 和 role 从 JWT Token 自动提取**，客户端无需传任何参数
3. 用于导航栏、头像旁的红点徽标提示
4. 应做实时查询，不缓存，保证数据最新

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 页面初始化（mounted）后获取初始角标计数；每次成功调用 mark-read / mark-read-batch / mark-all-read 后重新调用此接口刷新计数；可设置 30 秒定时轮询 |
| **请求构造** | 无需任何参数；Token 由 axios 拦截器自动附加                  |
| **响应处理** | 将 `data`（整数）绑定到顶部导航栏 `el-badge` 的 `:value` 属性；`data=0` 时设置 `:hidden="true"` 隐藏角标 |
| **注意事项** | 返回值为整数而非对象，直接取 `json.data`；执行"标记已读"后需主动调用此接口更新角标，不能依赖自动推送 |

**接口备注与改进建议**

- **已知限制**：广播通知 isRead 全局共享，计数可能不准确（任意用户标记已读后所有人计数下降）
- **潜在改进**：引入通知-用户关联表后，此接口才能返回真实的个人未读数；或引入 WebSocket 服务端推送，替代客户端轮询
- **前后端约定**：data=0 时前端不显示红点；若需显示文字角标（如"99+"），前端自行处理超出阈值的显示逻辑（后端只返回实际整数）

---

### 6.6 获取最新通知 📖

**功能描述**: 获取当前登录用户最新的几条通知，用于首页通知预览

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/notification/latest`
- **权限**: 📖 ALL

**请求参数 (Params)**

| Key   | Value示例 | Description             |
| ----- | --------- | ----------------------- |
| limit | 5         | 返回条数，默认5（可选） |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "id": 10,
      "title": "管理员操作日志审计提醒",
      "content": "请各管理员于本周五前完成操作日志自查并提交报告。",
      "type": "SYSTEM",
      "senderId": 1,
      "senderName": "超级管理员",
      "targetType": "ADMIN",
      "targetId": null,
      "targetRole": null,
      "isRead": 0,
      "priority": "HIGH",
      "createTime": "2025-10-26 09:00:00"
    },
    {
      "id": 4,
      "title": "系统维护通知",
      "content": "系统将于本周六凌晨2:00-4:00进行维护升级，期间无法访问。",
      "type": "SYSTEM",
      "senderId": 1,
      "senderName": "超级管理员",
      "targetType": "ALL",
      "targetId": null,
      "targetRole": null,
      "isRead": 0,
      "priority": "HIGH",
      "createTime": "2025-10-26 09:00:00"
    }
  ]
}
```

> 💡 **返回结构说明**：每条通知包含完整字段（`senderName`、`targetType`、`isRead`、`priority`），与 6.2 保持一致，前端可直接渲染。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                                          | Params                         | 预期结果                                                     |
| ---------- | ------------------------------------------------- | ------------------------------ | ------------------------------------------------------------ |
| TC-6.6-001 | 员工获取最新5条通知（用employeeToken，默认limit） | 不传limit                      | 200，返回最多5条通知数组，包含完整字段                       |
| TC-6.6-002 | 管理员获取最新通知（用adminToken）                | limit=5                        | 200，返回5条管理员可见通知（ALL+ADMIN类型，共6条可见所以limit=5生效截断） |
| TC-6.6-101 | 指定limit=3                                       | limit=3                        | 200，返回最多3条通知数组                                     |
| TC-6.6-102 | limit超出实际通知数                               | limit=100                      | 200，返回实际条数（不足100条则全部返回）                     |
| TC-6.6-901 | 越权防护：不同用户结果不同                        | 分别用employeeToken/adminToken | 200，两者返回的通知列表内容不同                              |

**各测试用例 Params（Bulk Edit）**

```
// TC-6.6-001 员工默认limit（不传）
```

```
// TC-6.6-002 管理员获取最新通知（用adminToken）
limit:5
```

```
// TC-6.6-101 指定limit=3
limit:3
```

```
// TC-6.6-102 limit超出实际数量
limit:100
```

**业务规则**

1. 按 create_time 倒序返回最新通知
2. **userId 和 role 从 JWT Token 自动提取**，客户端无需传参
3. limit 参数可选，不传时默认返回5条
4. 实际通知数不足 limit 时返回全部，不报错
5. 返回字段与 6.2 保持一致（完整通知信息）
6. 适用于首页通知预览面板、下拉通知列表

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 顶部导航栏通知图标被点击、通知下拉面板展开时触发；或首页"最新通知"卡片组件 mounted 时自动调用 |
| **请求构造** | limit 参数可选，根据 UI 展示需求传入（下拉面板常用 5，首页预览卡片常用 3）；Token 由请求拦截器自动附加 |
| **响应处理** | 成功：渲染通知下拉列表（展示 title/createTime/isRead）；data 为空数组时展示"暂无通知"；点击某条通知跳转详情并调用 6.7 mark-read |
| **注意事项** | 返回值是数组，非分页对象——不含 total/pages；若下拉面板需要"查看全部"功能，点击后跳转至使用 6.2 的通知列表页 |

**接口备注与改进建议**

- **已知限制**：仅按 createTime 倒序排列，不优先展示未读通知；实际通知不足 limit 时无提示，前端需自行判断
- **潜在改进**：增加 `isRead=0` 的未读优先排序，与 6.2 的排序逻辑保持一致；增加可选参数 `onlyUnread=true` 支持"只看未读最新通知"模式
- **前后端约定**：data=[] 时前端不显示"加载更多"按钮；isRead 字段前端做未读高亮处理（如加粗/蓝点）

---

### 6.7 标记为已读 📖 

**功能描述**: 用户标记指定通知为已读

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/notification/mark-read/{id}`
- **权限**: 📖 ALL

**请求参数 (Path Variable)**

| Key  | Value示例 | Description |
| ---- | --------- | ----------- |
| id   | 1         | 通知ID      |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "已标记为已读",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                                                     | URL                             | 预期结果                              |
| ---------- | ------------------------------------------------------------ | ------------------------------- | ------------------------------------- |
| TC-6.7-001 | 标记自己的 PERSONAL 通知为已读（employeeToken=E001，id=3，targetId=1，**未读**） | /api/notification/mark-read/3   | 200，已标记为已读                     |
| TC-6.7-002 | 标记广播类通知为已读（employeeToken=E001，id=1，ALL类型）    | /api/notification/mark-read/1   | 200，已标记为已读                     |
| TC-6.7-101 | 对已读通知重复标记（id=5，targetId=1，E001自己的PERSONAL通知，初始 is_read=1；不依赖 001 先执行） | /api/notification/mark-read/5   | 200，操作成功（is_read 计数再次累加） |
| TC-6.7-201 | 标记不存在的通知                                             | /api/notification/mark-read/999 | 错误，通知不存在                      |
| TC-6.7-901 | 员工(E001/userId=1)尝试标记他人 PERSONAL 通知已读（id=8，targetId=3，即E003/张伟） | /api/notification/mark-read/8   | **403**，无权操作他人的私人通知       |

> 💡 **种子数据说明**：E001（userId=1）的 PERSONAL 通知仅有两条——`id=3`（未读，is_read=0）和 `id=5`（已读，is_read=1）。TC-6.7-001 使用 id=3 覆盖"标记自己 PERSONAL 通知"的核心场景；TC-6.7-101 使用 id=5 验证计数器累加（重复调用 is_read 再次 +1，不依赖其他用例先执行）。

**各测试用例 URL**

```
// TC-6.7-001 标记 E001 自己的 PERSONAL 未读通知（id=3，targetId=1）
PUT {{baseUrl}}/api/notification/mark-read/3

// TC-6.7-002 标记 ALL 广播通知（id=1，E001 有权访问）
PUT {{baseUrl}}/api/notification/mark-read/1

// TC-6.7-101 重复标记 E001 自己的 PERSONAL 已读通知（id=5，初始 is_read=1，验证计数器再次累加）
PUT {{baseUrl}}/api/notification/mark-read/5

// TC-6.7-201 标记不存在的通知（id=999）
PUT {{baseUrl}}/api/notification/mark-read/999

// TC-6.7-901 员工(E001/userId=1)尝试标记他人PERSONAL通知已读（id=8，targetId=3，即E003/张伟）
// ⚠️ 文件夹默认已是 {{employeeToken}}，无需额外修改
PUT {{baseUrl}}/api/notification/mark-read/8
```

**业务规则**

1. `is_read` 字段作为**阅读次数计数器**（+1），而非布尔切换；重复调用会累加计数
2. 同步更新 update_time
3. 操作幂等，重复标记已读不报错、只累加计数
4. 用户打开通知详情时应自动调用此接口
5. 🔐 **所有权校验**：员工对 `PERSONAL` 类型通知只能操作 `targetId = 自己 userId` 且 `targetRole = 'EMPLOYEE'` 的，否则返回 **403**；广播类（ALL/EMPLOYEE/ADMIN）任意已登录员工均可触发计数。管理员不受限制。

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 用户点击打开通知详情时**静默自动调用**（不弹提示）；用户点击列表行"标记已读"按钮时 |
| **请求构造** | 路径参数 id 来自当前通知对象的 `notification.id`；无需 Body；Token 由拦截器自动附加 |
| **响应处理** | 静默调用：成功后本地将该通知的 isRead 置为 1（不弹 Toast）；调用 6.5 刷新未读角标；员工操作他人 PERSONAL 通知返回 403 时可忽略（用户界面不展示无权限通知） |
| **注意事项** | is_read 在后端是计数器（+1），重复调用会累加；前端只需关心 isRead 是否 ≥ 1 来决定样式，无需关心具体数值 |

**接口备注与改进建议**

- **已知限制**：is_read 设计为计数器而非布尔值，导致"重置为未读"逻辑复杂；广播类通知标记已读全局生效，无法实现用户级已读状态隔离
- **潜在改进**：将 is_read 改为布尔字段，或引入通知-用户关联表；可增加 `DELETE mark-read/{id}` 实现撤销已读（标记为未读）
- **前后端约定**：前端判断显示逻辑为 `isRead >= 1` 则视为已读（不做 `=== 1` 严格判断）；打开详情后无论当前 isRead 值，均触发此接口

---

### 6.8 批量标记为已读 📖

**功能描述**: 批量标记多条通知为已读

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/notification/mark-read-batch`
- **Content-Type**: `application/json`
- **权限**: 📖 ALL

**请求Body参数 (raw JSON)**

| Key  | Value示例 | Description |
| ---- | --------- | ----------- |
| ids  | [1, 2, 3] | 通知ID数组  |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "批量标记成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                                                     | Body关键字段  | 预期结果                              |
| ---------- | ------------------------------------------------------------ | ------------- | ------------------------------------- |
| TC-6.8-001 | 批量标记多条通知（employeeToken=E001，id=1/2为广播类，id=3为自己的PERSONAL） | ids=[1,2,3]   | 200，批量标记成功                     |
| TC-6.8-002 | 标记单条通知（数组只含1个）                                  | ids=[1]       | 200，批量标记成功                     |
| TC-6.8-101 | ids为空数组                                                  | ids=[]        | 200，操作成功（无变更）               |
| TC-6.8-102 | ids含不存在的通知                                            | ids=[998,999] | 200，对存在的通知标记（不存在的忽略） |
| TC-6.8-901 | 员工(E001/userId=1)批量标记包含他人 PERSONAL 通知（id=8，targetId=3，即E003/张伟） | ids=[8]       | **403**，无权操作他人的私人通知       |

**各测试用例 Body**

```json
// TC-6.8-001 批量标记多条通知
{
  "ids": [1, 2, 3]
}
```

```json
// TC-6.8-002 标记单条通知
{
  "ids": [1]
}
```

```json
// TC-6.8-101 ids为空数组
{
  "ids": []
}
```

```json
// TC-6.8-102 含不存在的通知ID
{
  "ids": [998, 999]
}
```

```json
// TC-6.8-901 员工(E001/userId=1)批量标记包含他人PERSONAL通知（id=8，属于E003/张伟，targetId=3）
// ⚠️ 需单独将此请求的 Authorization 改为 {{employeeToken}}（文件夹默认已是employeeToken，无需额外修改）
{
  "ids": [8]
}
```

**业务规则**

1. 一次请求可标记多条通知为已读（is_read 计数逐条+1）
2. ids 为空数组时不执行任何变更，接口正常返回200
3. ids 中若含不存在的 ID，跳过处理不报错
4. 适用于"全部已读"等批量操作场景
5. 🔐 **所有权校验**：员工对 `PERSONAL` 类型通知只能操作 `targetId = 自己 userId` 且 `targetRole = 'EMPLOYEE'` 的，否则返回 **403**；广播类任意已登录员工均可触发计数。管理员不受限制。

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 用户在通知列表页勾选多条通知后点击"批量已读"按钮；通知中心顶部"全部已读"按钮（若只需标记可见的通知，改用 6.9） |
| **请求构造** | ids 数组来自前端 el-table 多选框选中行的 `notification.id`；请求体格式 `{"ids": [1, 2, 3]}` |
| **响应处理** | 成功：批量更新本地列表中已选项的显示状态为已读（前端判断 isRead >= 1 即为已读）；取消多选状态；调用 6.5 刷新未读角标；失败（403）：ElMessage.error("无权限操作") |
| **注意事项** | 员工对广播类通知（ALL/EMPLOYEE/ADMIN）可批量标记；对包含他人 PERSONAL 通知的批量请求将返回 403；建议前端在提交前过滤掉已是已读的通知（减少无效请求，但后端也能正常处理） |

**接口备注与改进建议**

- **已知限制**：ids 中有一个无权限的即整批拒绝（全部或全不）；广播通知标记结果全局可见
- **潜在改进**：支持部分成功模式（返回成功/失败 ids 列表，前端只更新成功的部分）；引入个人已读表后实现用户级隔离
- **前后端约定**：ids 为空数组时前端可直接不调用此接口（但调用也不报错）；建议前端勾选数量为 0 时禁用"批量已读"按钮

---

### 6.9 标记所有为已读 📖

**功能描述**: 将当前登录用户的所有未读通知一键标记为已读

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/notification/mark-all-read`
- **Content-Type**: 无需Body
- **权限**: 📖 ALL

**返回数据结构**

```json
{
  "code": 200,
  "msg": "所有通知已标记为已读",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                                  | Token                                 | 预期结果                                                     |
| ---------- | ----------------------------------------- | ------------------------------------- | ------------------------------------------------------------ |
| TC-6.9-001 | 员工一键全部已读（用employeeToken）       | employeeToken                         | 200，所有通知已标记为已读                                    |
| TC-6.9-002 | 管理员一键全部已读（用adminToken）        | adminToken                            | 200，所有通知已标记为已读                                    |
| TC-6.9-101 | 无未读通知时调用（幂等）                  | employeeToken（已全部已读后再次调用） | 200，操作成功（0条更新，不报错）                             |
| TC-6.9-102 | 全部已读后验证未读计数为0（文件夹内联动） | employeeToken（TC-6.9-001 之后）      | 调用 GET /api/notification/unread-count，返回 data=0；**此请求放置于 6.9 文件夹中**，URL 填写 `{{baseUrl}}/api/notification/unread-count` |
| TC-6.9-901 | JWT越权防护：无法标记他人通知             | employeeToken                         | 200，只标记当前用户（empId=1）的通知，不影响他人             |

**业务规则**

1. 标记当前登录用户所有 is_read=0 的通知为已读（is_read 计数 +1）
2. **userId 从 JWT Token 自动提取**，客户端无需传任何参数
3. 防止越权：用户只能标记自己的通知为已读，无法通过参数影响他人
4. 当前用户无未读通知时调用不报错，正常返回
5. 操作幂等
6. 适用于通知页"一键全部已读"功能按钮

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 用户点击通知页面中的"一键全部已读"按钮；建议在按钮处加 loading 状态防止重复点击 |
| **请求构造** | 无需任何参数或 Body；Token 由拦截器自动附加                  |
| **响应处理** | 成功：本地把所有展示中的通知标记为已读状态（前端判断 isRead >= 1 即为已读，无需关心具体数值）；调用 6.5 刷新未读角标为 0（或直接将 Badge 隐藏）；无需弹出成功提示 |
| **注意事项** | 接口幂等，重复点击不报错；广播通知全局标记，可能影响其他用户的 isRead 状态（当前已知限制）；操作后无需再查询 6.5，直接将前端角标置 0 即可减少一次请求 |

**接口备注与改进建议**

- **已知限制**：广播通知全局标记，会影响其他用户的已读状态；当前用户无未读通知时调用也正常返回（幂等），无副作用
- **潜在改进**：引入通知-用户关联表后，此操作只影响当前用户的已读记录，不影响他人
- **前后端约定**：成功后前端直接将角标清零（无需再调 6.5，减少请求）；若后端引入个人已读表后，此接口语义不变但作用范围从全局缩小到个人

---

### 6.10 删除通知 📖

**功能描述**: 用户删除通知，支持单条（`ids=[1]`）和批量（`ids=[1,2,3]`）两种模式。原 `DELETE /{id}` 已合并至本接口，统一使用 `DELETE /batch` + `BatchDeleteRequest` 格式

**接口信息**

- **请求方法**: `DELETE`
- **请求路径**: `{{baseUrl}}/api/notification/batch`
- **Content-Type**: `application/json`
- **权限**: 📖 ALL

**请求Body参数 (raw JSON)**

| Key  | Value示例 | Description                          |
| ---- | --------- | ------------------------------------ |
| ids  | [1, 2, 3] | 通知ID数组（单条传 `[1]`，批量传多个） |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "删除成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号    | 测试场景                                                     | Body关键字段               | 预期结果                            |
| ----------- | ------------------------------------------------------------ | -------------------------- | ----------------------------------- |
| TC-6.10-001 | 管理员删除单条种子通知（adminToken，id=200）                 | ids=[200]                  | 200，删除成功                       |
| TC-6.10-002 | 员工(E001/employeeToken)删除自己PERSONAL通知（id=205）       | ids=[205]                  | 200，删除成功                       |
| TC-6.10-003 | 管理员批量删除多条种子通知（adminToken）                     | ids=[201,202,203]          | 200，删除成功                       |
| TC-6.10-004 | 批量删除单条（数组含1个，id=204）                            | ids=[204]                  | 200，删除成功                       |
| TC-6.10-005 | 员工(E001)批量删除自己的PERSONAL通知（id=206）               | ids=[206]                  | 200，删除成功                       |
| TC-6.10-101 | 重复删除同一条通知（依赖 TC-6.10-001）                       | ids=[200]                  | 错误，通知不存在                    |
| TC-6.10-102 | ids为空数组                                                  | ids=[]                     | 200，操作成功（无变更）             |
| TC-6.10-103 | ids含不存在的ID                                              | ids=[997,998,999]          | 200，对存在的删除，不存在的忽略     |
| TC-6.10-201 | 删除不存在的通知                                             | ids=[999]                  | 错误，通知不存在                    |
| TC-6.10-901 | 员工(E001/userId=1)尝试删除广播类通知（ALL类型，id=1）       | ids=[1]                    | **403**，员工只能删除自己的私人通知 |
| TC-6.10-902 | 员工(E001)尝试删除他人PERSONAL通知（id=8，targetId=3）       | ids=[8]                    | **403**，员工只能删除自己的私人通知 |
| TC-6.10-903 | 员工批量删除混入广播类和他人PERSONAL通知                     | ids=[1, 8]                 | **403**，员工只能删除自己的私人通知 |

> 💡 **种子数据说明**：`id=200`~`206` 均为 `PERSONAL, targetId=1`（E001），已在 `init_database_complete.sql` 中预置。`id=1` 为 ALL 广播通知。`id=8` 为 PERSONAL，`targetId=3`（E003/张伟）。

**各测试用例 Body**

```json
// TC-6.10-001 管理员删除单条种子通知（id=200，PERSONAL，targetId=1）
{
  "ids": [200]
}
```

```json
// TC-6.10-002 员工(E001)删除自己的PERSONAL通知（id=205，targetId=1）
// ⚠️ 需将此请求的 Authorization 改为 {{employeeToken}}
{
  "ids": [205]
}
```

```json
// TC-6.10-003 管理员批量删除多条种子通知（id=201,202,203）
{
  "ids": [201, 202, 203]
}
```

```json
// TC-6.10-004 删除单条（使用数组形式，id=204）
{
  "ids": [204]
}
```

```json
// TC-6.10-005 员工(E001)批量删除自己的PERSONAL通知（id=206，targetId=1）
// ⚠️ 需将此请求的 Authorization 改为 {{employeeToken}}
{
  "ids": [206]
}
```

```json
// TC-6.10-101 重复删除（依赖TC-6.10-001已删除id=200）
{
  "ids": [200]
}
```

```json
// TC-6.10-102 ids为空数组
{
  "ids": []
}
```

```json
// TC-6.10-103 含不存在的通知ID
{
  "ids": [997, 998, 999]
}
```

```json
// TC-6.10-201 删除不存在的通知（id=999）
{
  "ids": [999]
}
```

```json
// TC-6.10-901 员工(E001)尝试删除广播ALL类型通知（id=1）
// ⚠️ 需将此请求的 Authorization 改为 {{employeeToken}}
{
  "ids": [1]
}
```

```json
// TC-6.10-902 员工(E001)尝试删除他人PERSONAL通知（id=8，targetId=3=E003/张伟）
// ⚠️ 需将此请求的 Authorization 改为 {{employeeToken}}
{
  "ids": [8]
}
```

```json
// TC-6.10-903 员工批量删除混入广播和他人PERSONAL（id=1+id=8）→ 应返回403
// ⚠️ 需将此请求的 Authorization 改为 {{employeeToken}}
{
  "ids": [1, 8]
}
```

**业务规则**

1. 物理删除，数据不可恢复；单条删除是批量删除 `ids=[1]` 的特例
2. ids 为空数组时不执行任何删除，正常返回200
3. ids 中若含不存在的 ID，跳过处理不报错
4. 🔐 **所有权校验**：**员工**只能删除 `targetType=PERSONAL` 且 `targetId=自己 userId` 且 `targetRole='EMPLOYEE'` 的通知，否则返回 **403**；**管理员**可删除任意通知。所有 ids 校验全部通过后才批量执行删除，避免部分成功

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 用户点击通知详情页/列表行"删除"按钮（单条 `ids=[id]`）；勾选多条后点击"批量删除"（批量 `ids=[...]`）；管理员"清空所有通知"功能（先查全部 id，再批量删除） |
| **请求构造** | `DELETE /api/notification/batch`，Body 格式 `{"ids": [1, 2, 3]}`；ids 来自前端选中行的 `notification.id`；需弹确认对话框 |
| **响应处理** | 成功：从列表移除已选项，取消多选状态，刷新 6.5 未读计数；失败（403）：显示"部分通知无权删除"；失败（其他）：ElMessage.error(json.msg) |
| **注意事项** | 物理删除不可恢复，必须弹确认框；ids 为空时前端禁用"删除"按钮；员工批量删除中包含广播类或他人 PERSONAL 通知时整批请求被拒绝（403） |

**接口备注与改进建议**

- **已知限制**：全部或全不原则——ids 中有一个无权限的整批拒绝，无法部分成功
- **潜在改进**：改为部分成功模式，返回 `{"success": [1,2], "failed": [3]}` 结构；引入软删除
- **前后端约定**：Body 格式统一为 `{"ids": [...]}` 而非裸数组；批量删除前弹出含数量的确认文案

### 数据字典

**通知类型 (type)**

- `SYSTEM` - 系统通知
- `COURSE` - 培训通知
- `LEAVE` - 请假通知
- `ABSENCE` - 缺勤通知
- `OTHER` - 其他

**目标类型 (target_type)**

- `ALL` - 所有人
- `EMPLOYEE` - 所有员工
- `ADMIN` - 所有管理员
- `PERSONAL` - 指定单个用户

**优先级 (priority)**

- `HIGH` - 高（重要通知，红色显示）
- `NORMAL` - 普通（默认）
- `LOW` - 低（灰色显示）

**已读状态 (is_read)**

- `0` - 未读
- `1` - 已读

**目标角色 (target_role)**

- `EMPLOYEE` - PERSONAL通知目标为员工（对应 `employee` 表中的用户）
- `ADMIN` - PERSONAL通知目标为管理员（对应 `admin` 表中的用户）
- `null` - 广播类通知（targetType=ALL/EMPLOYEE/ADMIN）不使用此字段；该字段用于区分 admin 表与 employee 表中相同 ID 的不同用户，防止跨表ID碰撞导致的数据越权问题

## 七、培训文件模块 (TrainingFileController)

**Controller文件**: `com.example.controller.TrainingFileController`  
**模块说明**: 管理培训资料文件的上传、下载、分类和统计  
**权限说明**: 

- 🔐 管理员：上传文件、更新文件信息、删除文件
- 📖 所有用户：下载文件、查看文件列表

---

### 7.1 上传文件 🔐 

**功能描述**: 管理员上传培训文件到服务器并记录到数据库

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/file/upload`
- **Content-Type**: `multipart/form-data`
- **权限**: 🔐 ADMIN

**请求Body参数 (form-data)**

| Key         | Type | Value示例                  | Description                                                  |
| ----------- | ---- | -------------------------- | ------------------------------------------------------------ |
| file        | File | *(点击 Select Files 选择)* | 文件本体，**必填**                                           |
| title       | Text | 银行员工手册（2026版）     | 文件标题，**必填**                                           |
| category    | Text | 规章制度                   | 文件分类，**必填**，**必须是 `training_category` 表中已有的类别名称**（可通过 `GET /api/category` 获取） |
| description | Text | 2026年版银行员工手册       | 文件描述（可选）                                             |

**文件分类参考值**（category 字段值**必须**是 `training_category` 表中已有的类别名称，传入不存在的分类会返回 500 错误）

> 💡 **查询当前可用类别**：调用 `GET /api/category` 获取完整列表（7.9 接口）。种子数据默认类别如下：

- `规章制度`
- `合规培训`
- `业务规范`
- `业务培训`
- `案例分析`
- `技术文档`
- `入职培训`

> 如需使用其他分类，请管理员先通过 `POST /api/category`（7.10 接口）新建对应类别，再上传文件。

**Postman 操作步骤**

1. 点击 `Body` 选项卡，选择 `form-data`

2. 点击右上角的 `Bulk Edit` 按钮，粘贴以下文本字段：

   ```
   title:银行员工手册（2026版）
   category:规章制度
   description:2026年版银行员工手册
   ```

3. 点击 `Key-Value Edit` 返回表格视图

4. 手动新增一行：Key 填 `file`，将 Type 下拉改为 `File`，然后点击 `Select Files` 选择本地文件

**返回数据结构**

```json
{
  "code": 200,
  "msg": "文件上传成功",
  "data": {
    "id": 9,
    "title": "银行员工手册（2026版）",
    "fileName": "员工手册2026.pdf",
    "filePath": "files/1741478400000_员工手册2026.pdf",
    "fileType": "pdf",
    "fileSize": 1048576,
    "category": "规章制度",
    "description": "2026年版银行员工手册",
    "uploaderId": 2,
    "uploaderName": "系统管理员",
    "downloadCount": 0,
    "createTime": "2026-03-09T02:00:00.000+00:00",
    "updateTime": "2026-03-09T02:00:00.000+00:00"
  }
}
```

> 💡 **返回结构说明**：`data` 返回完整的文件记录对象，包含后端自动填充的 `uploaderId`/`uploaderName`（来自 JWT）、`filePath`（服务器存储路径）、`fileType`（文件扩展名小写）、`fileSize`（字节数）、`downloadCount`（初始为0）。前端可将 `data.id` 存储为环境变量供后续下载/查询验证使用。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                                       | form-data关键字段                                            | 预期结果                                                     |
| ---------- | ---------------------------------------------- | ------------------------------------------------------------ | ------------------------------------------------------------ |
| TC-7.1-001 | 上传PDF文件（含description）                   | file=PDF文件, title=..., category=规章制度, description=...  | 200，返回完整文件记录，uploaderId/uploaderName自动填充       |
| TC-7.1-002 | 上传DOCX文档                                   | file=DOCX文件, title=..., category=业务培训                  | 200，fileType=docx                                           |
| TC-7.1-003 | 上传XLSX表格                                   | file=XLSX文件, title=..., category=合规培训                  | 200，fileType=xlsx                                           |
| TC-7.1-004 | 上传PPTX演示                                   | file=PPTX文件, title=..., category=案例分析                  | 200，fileType=pptx                                           |
| TC-7.1-005 | superAdmin上传文件                             | file=任意文件, title=..., category=技术文档（使用superAdminToken） | 200，uploaderName为超级管理员姓名                            |
| TC-7.1-101 | 最小必填项（不传description）                  | file=PDF文件, title=..., category=入职培训（无description字段） | 200，description字段返回null                                 |
| TC-7.1-102 | 文件名含中文或特殊字符                         | file=文件名包含中文的文件                                    | 200，fileName正确显示原始中文文件名，filePath含时间戳前缀    |
| TC-7.1-201 | 不上传文件（file为空）                         | 无file字段，只传title和category                              | 错误，文件不能为空                                           |
| TC-7.1-202 | title为空                                      | file=PDF, title=（空字符串）, category=规章制度              | 错误，文件标题不能为空                                       |
| TC-7.1-203 | category为空                                   | file=PDF, title=..., category=（空字符串）                   | 错误，文件分类不能为空                                       |
| TC-7.1-204 | 同一请求传入两个 `file` 字段（模拟批量上传）   | 两行file字段各选不同文件，title=..., category=...            | 200，Spring MVC 仅绑定第一个 file，第二个文件被静默丢弃；数据库中只新增一条记录；**接口不报错**，等同于单文件上传（验证：调用 7.3 确认只多了一条记录） |
| TC-7.1-205 | category 传入 training_category 表中不存在的值 | file=PDF文件, title=..., category=不存在的分类XYZ            | 500，返回 msg 含「不存在，请先在类别管理中新建」             |
| TC-7.1-901 | employee权限访问                               | 主请求使用employeeToken；同时验证adminToken应200、superAdminToken应200 | employee：403权限不足；admin：200成功；superAdmin：200成功   |

**各测试用例 Bulk Edit 参数**

```
// TC-7.1-001 上传PDF文件（含description）——需在Key-Value Edit中手动添加file字段（Type=File）
title:银行员工手册（2026版）
category:规章制度
description:2026年版银行员工手册，含最新制度修订内容
```

```
// TC-7.1-002 上传DOCX文档
title:客户服务操作规程
category:业务培训
description:客户服务标准操作流程2026版
```

```
// TC-7.1-003 上传XLSX表格
title:员工绩效考核指标表
category:合规培训
description:2026年度员工绩效考核量化指标
```

```
// TC-7.1-004 上传PPTX演示
title:新员工入职培训课件
category:案例分析
description:新员工入职培训第一课演示文稿
```

```
// TC-7.1-005 superAdmin上传文件（Authorization覆盖为 {{superAdminToken}}）
title:系统架构技术文档
category:技术文档
description:银行核心系统架构设计说明
```

```
// TC-7.1-101 最小必填项（不传description）
title:最简上传测试
category:入职培训
```

```
// TC-7.1-201 缺少file字段（仅填文本字段，不添加file行）——验证后端校验
title:缺少文件测试
category:规章制度
```

```
// TC-7.1-202 title为空字符串
title:
category:规章制度
```

```
// TC-7.1-203 category为空字符串
title:分类为空测试
category:
```

> ⚠️ **TC-7.1-204 模拟批量上传** — 此用例**无法通过 Bulk Edit 配置**，必须在 **Key-Value Edit** 手动操作：
>
> 1. 添加文本字段两行（Bulk Edit 粘贴）：
>
>    ```
>    title:批量上传测试
>    category:技术文档
>    ```
>
> 2. 切换到 Key-Value Edit，手动新增 **两行** file 字段：
>
>    - 第一行：Key = `file`，Type 改为 `File`，选择本地文件 A（如 `test_a.pdf`）
>    - 第二行：Key = `file`，Type 改为 `File`，选择本地文件 B（如 `test_b.docx`）
>
> 3. 发送请求后验证：响应为 200，`data.fileName` 为文件 A 的名称；调用 `GET /api/file/page` 确认仅新增一条记录（文件 B 被丢弃）
>
> 📌 **行为说明**：`@RequestParam("file") MultipartFile file` 仅绑定请求中第一个同名字段，Spring MVC 不抛出异常，不通知调用方有多余文件被忽略。这是已知限制，不属于 bug。**批量上传请多次独立调用本接口（7.1），每次一个文件。**

```
// TC-7.1-205 category 不在 training_category 表中（应报错）
title:分类不存在测试
category:不存在的分类XYZ
```

```
// TC-7.1-901 employee权限访问（Authorization覆盖为 {{employeeToken}}）
title:权限测试文件
category:技术文档
```

**业务规则**

1. `file`、`title`、`category` 为必填；`description` 可选，不传时数据库存 NULL；**`category` 的值必须是 `training_category` 表中已有的类别名称**，不存在则返回 500（先调 7.10 新建类别，再上传文件）
2. `uploaderId` 和 `uploaderName` **由后端从 JWT Token 自动提取并强制填充**，客户端无需传递，传入将被忽略，防止冒充他人身份上传文件
3. 文件存储至服务器 `files/` 目录，存储文件名格式为 `{时间戳}_{原始文件名}`，数据库 `fileName` 字段保留原始文件名
4. `fileType` 字段自动从原始文件名的扩展名中提取（小写），如 `pdf`、`docx`、`xlsx`、`pptx`
5. `fileSize` 自动读取上传文件的字节数
6. `downloadCount` 初始为 `0`，每次调用 7.2 下载接口后自动 +1
7. 文件大小上限受系统配置 `max_file_size`（默认 10MB = 10485760 字节）约束，超出时后端抛出异常
8. 仅 ADMIN 和 SUPER_ADMIN 角色可上传；员工访问返回 403

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 管理员在文件管理页面填写标题/分类/描述并选择本地文件后，点击"上传"按钮触发 |
| **请求构造** | 使用 `FormData` 对象：`formData.append('file', fileInput.files[0])`；title/category/description 来自表单输入；**不要传递 uploaderId/uploaderName**（后端自动从 JWT 读取） |
| **响应处理** | 成功（code=200）：`ElMessage.success("文件上传成功")`，刷新 7.3 文件列表；失败：展示后端返回的 `msg` 错误提示（如文件为空、标题为空等） |
| **注意事项** | Content-Type 必须为 `multipart/form-data`（使用 axios 发送 FormData 时会自动设置，**不要手动设置 Content-Type 为 application/json**）；建议前端在上传前做文件大小客户端校验（≤10MB），避免大文件上传失败才报错 |

**接口备注与改进建议**

- **已知限制**：不支持批量文件上传（每次只能上传一个文件）；文件存储在本地 `files/` 目录，服务器迁移时需同步迁移文件
- **潜在改进**：将文件存储迁移至 OSS/MinIO 等对象存储，解耦文件与服务器；支持文件覆盖上传（同标题/路径时不重复存储）
- **已实现**：`category` 字段已通过 `TrainingCategoryService.existsByName()` 校验，传入不存在的分类会返回 500，前端应优先以 `GET /api/category` 接口返回的列表内容填充分类下拉框
- **前后端约定**：时间字段格式为 ISO 8601（`2026-03-09T02:00:00.000+00:00`），前端显示时需格式化；`fileSize` 单位为字节，前端展示时需换算为 KB/MB；`fileType` 为小写扩展名字符串（如 `pdf`），前端可据此显示对应图标

---

### 7.2 下载文件 📖 

**功能描述**: 所有已认证用户均可下载培训文件；每次下载成功后 `downloadCount` 自动 +1

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/file/download/{id}`
- **权限**: 📖 ALL（所有已登录用户，后端已添加 `@PreAuthorize` 注解确保认证）
- **Content-Type**: 响应为 `application/octet-stream`（文件流），非 JSON

**请求参数 (Path Variable)**

| Key  | Type    | Value示例            | Description                                         |
| ---- | ------- | -------------------- | --------------------------------------------------- |
| id   | Integer | `{{uploadedFileId}}` | 文件ID，来自 TC-7.1-001 的 Tests 脚本保存的环境变量 |

**Postman 操作步骤**

1. 确认已执行 TC-7.1-001，环境变量 `uploadedFileId` 已被写入
2. 将 URL 设为 `{{baseUrl}}/api/file/download/{{uploadedFileId}}`
3. 正向测试（TC-7.2-001）：点击 `Send and Download`（右侧下拉箭头）而**不是**普通的 Send，否则响应体只显示二进制乱码
4. 弹出保存对话框后选择本地目录，确认文件名与上传时一致（不含时间戳前缀）
5. 异常测试（TC-7.2-201 / 202）：使用普通 Send 即可，响应为 JSON 错误信息

**Tests 脚本**

```javascript
// 正向测试（文件流响应，不能使用 pm.response.json()）
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("Content-Disposition 含 attachment", () => {
    pm.expect(pm.response.headers.get("Content-Disposition")).to.include("attachment");
});
```

```javascript
// 错误用例测试（JSON 错误响应，可解析）
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

**测试用例表**

| 用例编号   | 测试场景                             | URL                                                          | 预期结果                                                     |
| ---------- | ------------------------------------ | ------------------------------------------------------------ | ------------------------------------------------------------ |
| TC-7.2-001 | 下载已上传的PDF文件（adminToken）    | `/api/file/download/{{uploadedFileId}}`                      | 200，响应头含 `Content-Disposition: attachment; filename=...`，文件流正常返回 |
| TC-7.2-002 | 下载另一格式文件（uploadedFileId2）  | `/api/file/download/{{uploadedFileId2}}`                     | 200，文件流正常返回，文件名与上传时一致                      |
| TC-7.2-101 | 重复下载同一文件（第二次下载）       | `/api/file/download/{{uploadedFileId}}`                      | 200；调用 7.4 查询该文件，`downloadCount` 应比 TC-7.2-001 执行前 +2 |
| TC-7.2-201 | id不存在                             | `/api/file/download/9999`                                    | 错误，文件不存在（JSON错误响应）                             |
| TC-7.2-202 | DB记录存在但物理文件缺失（种子数据） | `/api/file/download/1`                                       | 错误，文件不存在（`files/handbook.pdf` 不在服务器上）        |
| TC-7.2-901 | employee也能下载（验证ALL权限）      | `/api/file/download/{{uploadedFileId}}`（使用 `{{employeeToken}}`） | 200，员工可正常下载，不返回403                               |

**各测试用例 URL**

```
// TC-7.2-001 下载已上传的PDF文件（adminToken，使用 Send and Download）
GET {{baseUrl}}/api/file/download/9

// TC-7.2-002 下载另一格式文件（adminToken）
GET {{baseUrl}}/api/file/download/10

// TC-7.2-101 重复下载同一文件（第二次，adminToken）
GET {{baseUrl}}/api/file/download/10

// TC-7.2-201 id不存在（应报错）
GET {{baseUrl}}/api/file/download/9999

// TC-7.2-202 DB记录存在但物理文件缺失的种子数据（应报错）
GET {{baseUrl}}/api/file/download/1

// TC-7.2-901 employee权限（Authorization覆盖为 {{employeeToken}}，应200）
GET {{baseUrl}}/api/file/download/11
```

**业务规则**

1. 每次下载成功，`downloadCount` 自动 +1（由后端 `incrementDownloadCount()` 完成，不由前端控制）
2. 响应 `Content-Disposition` 头中的文件名使用 URL 编码的**原始文件名**（不含时间戳前缀），浏览器保存时会自动解码还原为中文名
3. 支持所有文件类型和大小（上限受 `max_file_size` 系统配置控制，默认 10MB）
4. 权限为 ALL，任何已登录用户（SUPER_ADMIN / ADMIN / EMPLOYEE）均可下载
5. 若数据库记录存在但物理文件不存在（文件被手动删除或迁移），接口返回错误而非 404

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 用户点击文件列表中的"下载"按钮时触发                         |
| **请求构造** | 直接构造 URL `GET /api/file/download/{id}` 并用 `window.open(url)` 打开，或用 `<a href="..." download>` 标签；注意携带 Authorization header（若后端要求认证） |
| **响应处理** | 浏览器会自动触发下载对话框；若使用 axios 下载，需设置 `responseType: 'blob'` 后用 `URL.createObjectURL` 构造临时下载链接 |
| **注意事项** | `window.open` 方式无法携带自定义 header，如鉴权必须通过 Cookie 或 URL Token；前端可在下载按钮旁展示 `downloadCount` 值（从 7.3 分页接口获取），引导用户关注热门文件 |

**接口备注与改进建议**

- **已知限制**：断点续传不支持（无 `Range` 请求头处理）；大文件下载无进度回调
- **潜在改进**：增加 `Range` 头支持实现断点续传；记录下载日志（谁在何时下载了哪个文件），用于审计
- **前后端约定**：`Content-Disposition` 格式为 `attachment; filename="<URL编码名>"; filename*=UTF-8''<URL编码名>`，现代浏览器优先解析 `filename*`

---

### 7.3 分页查询文件 📖 

**功能描述**: 分页查询培训文件列表，支持标题/分类/文件类型/上传者多条件组合筛选，以及按下载次数或上传时间排序。替代了原 hot-files（`sortBy=downloadCount`）和 latest-files（默认排序）两个独立接口

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/file/page`
- **权限**: 📖 ALL（所有已登录用户）

**请求参数 (Query Params)**

| Key          | 必填 | Value示例       | Description                                                  |
| ------------ | ---- | --------------- | ------------------------------------------------------------ |
| pageNum      | ✅    | `1`             | 页码，从 1 开始，默认 1                                      |
| pageSize     | ✅    | `10`            | 每页条数，默认 10                                            |
| title        | ❌    | `培训`          | 文件标题，模糊查询（`LIKE %keyword%`）                       |
| category     | ❌    | `规章制度`      | 文件分类，精确匹配                                           |
| fileType     | ❌    | `pdf`           | 文件类型，模糊匹配，大小写不敏感（种子数据为大写如 `PDF`，上传接口产生小写如 `pdf`，均可命中） |
| uploaderName | ❌    | `系统管理员`    | 上传者姓名，模糊查询                                         |
| sortBy       | ❌    | `downloadCount` | 排序字段: id, title, fileType, fileSize, category, downloadCount, createTime, uploaderName。默认 create_time DESC |
| sortOrder    | ❌    | `desc`          | 排序方向: asc / desc                                         |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "total": 8,
    "list": [
      {
        "id": 8,
        "title": "新员工入职指南",
        "fileName": "新员工指南.pdf",
        "filePath": "files/onboarding.pdf",
        "fileType": "PDF",
        "fileSize": 1048576,
        "category": "入职培训",
        "description": "新员工入职流程及注意事项",
        "uploaderId": 1,
        "uploaderName": "系统管理员",
        "downloadCount": 67,
        "createTime": "2026-03-09T02:00:00.000+00:00",
        "updateTime": "2026-03-09T02:00:00.000+00:00"
      }
    ],
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                           | URL                                                          | 预期结果                                                     |
| ---------- | ---------------------------------- | ------------------------------------------------------------ | ------------------------------------------------------------ |
| TC-7.3-001 | 基础分页（不加任何筛选）           | `/api/file/page?pageNum=1&pageSize=10`                       | 200，`total≥8`，`list.length≤10`，按 createTime 降序         |
| TC-7.3-002 | 按分类查询                         | `/api/file/page?pageNum=1&pageSize=10&category=规章制度`     | 200，list 中每条 `category=规章制度`（种子数据有 id=1、4 共2条） |
| TC-7.3-003 | 按文件类型查询                     | `/api/file/page?pageNum=1&pageSize=10&fileType=pdf`          | 200，list 中每条 fileType 包含 `pdf`（大小写不敏感，种子数据 id=1,4,7,8 为 PDF） |
| TC-7.3-004 | 标题模糊查询                       | `/api/file/page?pageNum=1&pageSize=10&title=培训`            | 200，list 中每条 title 含"培训"（种子数据 id=2,5,8 命中）    |
| TC-7.3-005 | 组合筛选（分类+类型）              | `/api/file/page?pageNum=1&pageSize=10&category=规章制度&fileType=pdf` | 200，同时满足两个条件（种子数据 id=1,4）                     |
| TC-7.3-006 | 按下载次数降序（替代 hot-files）   | `/api/file/page?pageNum=1&pageSize=5&sortBy=downloadCount`   | 200，list 中 `downloadCount` 严格降序，第一条为下载最多的文件 |
| TC-7.3-007 | 默认时间降序（替代 latest-files）  | `/api/file/page?pageNum=1&pageSize=5`                        | 200，list 中 `createTime` 降序，最近上传的文件在最前         |
| TC-7.3-008 | 小 pageSize 分页（验证分页正确性） | `/api/file/page?pageNum=1&pageSize=3`                        | 200，`list.length=3`，`pages=ceil(total/3)`，`total≥8`       |
| TC-7.3-009 | pageNum 超出范围                   | `/api/file/page?pageNum=999&pageSize=10`                     | 200，`list=[]`，`total≥8`（不报错，返回空列表）              |
| TC-7.3-100 | pageNum=0（边界：低于@Min(1)）     | `/api/file/page?pageNum=0&pageSize=10`                       | 错误，pageNum必须大于等于1                                   |
| TC-7.3-200 | pageSize=0（边界：低于@Min(1)）    | `/api/file/page?pageNum=1&pageSize=0`                        | 错误，pageSize必须大于等于1                                  |
| TC-7.3-201 | pageSize=999（边界：超过@Max(200)）| `/api/file/page?pageNum=1&pageSize=999`                      | 错误，pageSize不能超过200                                    |
| TC-7.3-901 | employee也能访问（ALL权限验证）    | `/api/file/page?pageNum=1&pageSize=10`（使用 `{{employeeToken}}`） | 200，员工可正常查询，不返回403                               |

**各测试用例 URL**

```
// TC-7.3-001 基础分页
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=10

// TC-7.3-002 按分类查询
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=10&category=规章制度

// TC-7.3-003 按文件类型查询（大小写不敏感）
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=10&fileType=pdf

// TC-7.3-004 标题模糊查询
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=10&title=培训

// TC-7.3-005 组合筛选（分类+文件类型）
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=10&category=规章制度&fileType=pdf

// TC-7.3-006 按下载次数降序（hot-files替代）
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=5&sortBy=downloadCount

// TC-7.3-007 默认时间降序（latest-files替代，不传sortBy）
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=5

// TC-7.3-008 小pageSize分页
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=3

// TC-7.3-009 pageNum超出范围
GET {{baseUrl}}/api/file/page?pageNum=999&pageSize=10
```

```
// TC-7.3-100 pageNum=0（@Min(1)校验）
GET {{baseUrl}}/api/file/page?pageNum=0&pageSize=10

// TC-7.3-200 pageSize=0（@Min(1)校验）
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=0

// TC-7.3-201 pageSize=999（@Max(200)校验）
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=999

// TC-7.3-901 employee权限（Authorization覆盖为 {{employeeToken}}，应200）
GET {{baseUrl}}/api/file/page?pageNum=1&pageSize=10
```

**业务规则**

1. 所有筛选参数均为可选，不传则不过滤该字段
2. 多个筛选参数同时传入时，取交集（AND 关系）
3. `title`、`uploaderName` 为模糊匹配（`LIKE %keyword%`）；`category`、`fileType` 同为模糊匹配，但预期传完整值
4. `fileType` 匹配大小写不敏感（MySQL 默认排序规则 `utf8mb4_unicode_ci` 不区分大小写）
5. `sortBy=downloadCount` 时按 `download_count DESC` 排序；其他值或不传时按 `create_time DESC` 排序（最新上传在前）
6. `pageNum` 超出实际页数时返回空 list，不报错；`total` 仍反映真实总数
7. `fileSize` 单位为字节，前端展示时需换算为 KB/MB
8. 权限为 ALL，任何已登录用户均可查询

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 文件管理列表页加载时、筛选条件变更时、翻页时触发             |
| **请求构造** | 从筛选表单读取 title/category/fileType/uploaderName/sortBy，与 pageNum/pageSize 一同拼入 Query Params；筛选条件为空时不传该参数（传空字符串也会被后端忽略） |
| **响应处理** | 成功时用 `data.list` 渲染表格，用 `data.total` 设置分页组件总数；失败时展示 `msg` 提示 |
| **注意事项** | `sortBy` 当前只支持 `downloadCount` 一个值；`fileSize` 单位为字节，前端展示时建议转换为 `KB` 或 `MB`；分类(category)建议前端使用下拉选择而非自由文本输入，保证与种子数据分类名一致 |

**接口备注与改进建议**

- **已知限制**：`category` 和 `fileType` 为自由文本，拼写不一致时查不到结果；`sortBy` 只支持 `downloadCount` 和默认时间，不支持按文件大小、标题排序
- **潜在改进**：将 `category` 改为枚举，前端用下拉专供；增加 `uploaderName` 精确匹配模式；增加 `sortBy=fileSize` 等排序选项
- **前后端约定**：`fileType` 字段值大小写由上传接口决定（历史数据为大写如 `PDF`，新上传接口产生小写如 `pdf`），前端展示时统一转大写；时间字段格式为 ISO 8601

### 7.4 根据ID查询文件信息 📖

**功能描述**: 查询指定文件的完整元数据（不下载文件内容）。常用于查看文件详情、或在 7.5 更新后立即调用本接口验证修改结果

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/file/{id}`
- **权限**: 📖 ALL（所有已登录用户）

**请求参数 (Path Variable)**

| Key  | Type    | Value示例 | Description                                                  |
| ---- | ------- | --------- | ------------------------------------------------------------ |
| id   | Integer | `4`       | 文件ID，种子数据 id=1~8 均可直接使用（仅查元数据，不需要真实物理文件） |

**完整URL示例**

```
GET {{baseUrl}}/api/file/4
GET {{baseUrl}}/api/file/{{uploadedFileId}}
GET {{baseUrl}}/api/file/9999
```

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "id": 4,
    "title": "风险管理制度",
    "fileName": "风险管理制度.pdf",
    "filePath": "files/risk_management.pdf",
    "fileType": "PDF",
    "fileSize": 2048576,
    "category": "规章制度",
    "description": "银行风险管理相关制度文件",
    "uploaderId": 1,
    "uploaderName": "系统管理员",
    "downloadCount": 15,
    "createTime": "2026-03-09T02:00:00.000+00:00",
    "updateTime": "2026-03-09T02:00:00.000+00:00"
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                       | URL                            | 预期结果                                                     |
| ---------- | ------------------------------ | ------------------------------ | ------------------------------------------------------------ |
| TC-7.4-001 | 查询种子数据中存在的文件       | `/api/file/4`                  | 200，`title=风险管理制度`，`downloadCount=15`，所有字段不为 null |
| TC-7.4-002 | 查询 TC-7.1-001 实际上传的文件 | `/api/file/{{uploadedFileId}}` | 200，`createTime`/`updateTime` 非 null，`uploaderId` 为当前登录管理员 id |
| TC-7.4-201 | id 不存在                      | `/api/file/9999`               | 错误，文件不存在                                             |
| TC-7.4-901 | employee也能查（验证ALL权限）  | `/api/file/4`（使用 `{{employeeToken}}`） | 200，员工可正常查询文件信息，不返回403                       |

**各测试用例 URL**

```
// TC-7.4-001 查询种子数据文件（id=4，风险管理制度）
GET {{baseUrl}}/api/file/4

// TC-7.4-002 查询 TC-7.1-001 上传的文件（需先执行 7.1-001）
GET {{baseUrl}}/api/file/{{uploadedFileId}}

// TC-7.4-201 id不存在
GET {{baseUrl}}/api/file/9999

// TC-7.4-901 employee权限（Authorization覆盖为 {{employeeToken}}，应200）
GET {{baseUrl}}/api/file/4
```

**业务规则**

1. 调用本接口**不会增加** `downloadCount`（只有实际下载 7.2 才会 +1）
2. 任何已登录用户均可查询（ALL 权限），无角色限制
3. id 不存在时返回业务错误，`data` 为 null
4. 种子数据 id=1~8 的 `filePath` 指向不存在的本地路径，但本接口只查数据库记录，不访问磁盘，可正常返回

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 文件列表点击"查看详情"时；或在 7.5 更新成功后立即调用本接口刷新前端展示的文件信息 |
| **请求构造** | `GET /api/file/{id}`，id 来自列表数据或环境变量              |
| **响应处理** | 成功时渲染详情面板（文件名、大小、分类、上传者、下载次数等）；失败时展示 `msg` 错误提示并关闭详情面板 |
| **注意事项** | `filePath` 是服务器存储路径（含时间戳前缀），不应直接展示给用户；展示用的文件名应使用 `fileName` 字段；`fileSize` 单位为字节，展示时需换算为 KB/MB |

**接口备注与改进建议**

- **已知限制**：无批量查询接口，获取多个 id 的信息需多次调用
- **潜在改进**：支持 `GET /api/file?ids=1,2,3` 批量查询；7.3 分页接口已含完整字段，大多数列表展示场景无需再单独调本接口
- **前后端约定**：`fileType` 大小写不一致（历史种子数据大写 `PDF`，新上传小写 `pdf`），前端展示时统一转大写；时间字段格式为 ISO 8601

---

### 7.5 更新文件信息（支持替换物理文件） 🔐 

**功能描述**: 管理员更新文件的标题、分类、描述等元数据；若同时上传新文件，则自动删除旧物理文件并替换为新文件。所有字段均为可选，只更新传入的字段。

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/file/update`
- **Content-Type**: `multipart/form-data`
- **权限**: 🔐 ADMIN

**请求Body参数 (form-data)**

| Key         | Type | Value示例              | Description                                          |
| ----------- | ---- | ---------------------- | ---------------------------------------------------- |
| id          | Text | 1                      | 文件ID，**必填**                                     |
| file        | File | *(选择新文件)*         | 替换文件（可选；提供则删除旧物理文件并保存新文件）   |
| title       | Text | 银行员工手册（2026版） | 新标题（可选；不传保持原值）                         |
| category    | Text | 规章制度               | 新分类（可选；不传保持原值）                         |
| description | Text | 2026年版               | 新描述（可选；不传保持原值；传空字符串则清空该字段） |

> 💡 **设计说明**：四种调用方式均合法：
>
> 1. **仅更新元数据**（不传 `file`）：只改标题/分类/描述，物理文件不受影响
> 2. **仅替换文件**（不传 title/category/description）：只换物理文件，元数据原封不动
> 3. **同时更新元数据和替换文件**：两者一起变
> 4. **仅传 id**：等同于 no-op（全部字段保持原值）

**返回数据结构**

```json
{
  "code": 200,
  "msg": "文件信息更新成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                      | form-data关键字段                                            | 预期结果                                                     |
| ---------- | ----------------------------- | ------------------------------------------------------------ | ------------------------------------------------------------ |
| TC-7.5-001 | 仅更新标题和描述（不换文件）  | id=1, title=银行员工手册（2026版）, description=2026年版     | 200，title/description已更新，filePath/fileSize不变          |
| TC-7.5-002 | 仅更新分类（不换文件）        | id=2, category=合规培训                                      | 200，category已更新，其余字段不变                            |
| TC-7.5-003 | 清空description（传空字符串） | id=3, description=（空字符串）                               | 200，description变为null                                     |
| TC-7.5-004 | 替换物理文件（不改元数据）    | id=1, file=新PDF文件                                         | 200，filePath/fileName/fileType/fileSize已更新，title/category不变；种子数据id=1旧路径`files/handbook.pdf`不在磁盘，`Files.deleteIfExists`静默跳过删除，不影响200返回 |
| TC-7.5-005 | 同时更新元数据和替换文件      | id=2, file=新Word文档, title=反洗钱培训资料（2026版）, category=合规培训 | 200，title/category已更新，物理文件也已替换                  |
| TC-7.5-101 | 仅传id（no-op验证）           | id=1                                                         | 200，调用7.5查询同一id，所有字段与更新前完全相同             |
| TC-7.5-201 | 不传id                        | （空form-data或只有file字段）                                | 错误，id不能为空                                             |
| TC-7.5-202 | id不存在                      | id=9999                                                      | 错误，文件不存在                                             |
| TC-7.5-203 | 新title与已有文件重复         | id=1, title=反洗钱培训资料（与id=2标题相同）                 | 错误，文件标题已存在                                         |
| TC-7.5-204 | 将 category 更新为不存在的值  | id=1, category=不存在的分类XYZ                               | 500，返回 msg 含「不存在，请先在类别管理中新建」             |
| TC-7.5-901 | employee权限访问              | 主请求使用employeeToken，id=1                                | 403权限不足；adminToken应200                                 |

**各测试用例 Bulk Edit 参数**

```
// TC-7.5-001 仅更新标题和描述
id:1
title:银行员工手册（2026版）
description:2026年版银行员工手册，含最新制度修订
```

```
// TC-7.5-002 仅更新分类
id:2
category:合规培训
```

```
// TC-7.5-003 清空description（传空字符串，Postman可直接留空）
id:3
description:
```

```
// TC-7.5-004 仅替换物理文件——需在Key-Value Edit手动添加file行（Type=File）
id:1
```

```
// TC-7.5-005 同时更新元数据和替换物理文件——需在Key-Value Edit手动添加file行（Type=File）
id:2
title:反洗钱培训资料（2026版）
category:合规培训
```

```
// TC-7.5-101 仅传id（no-op）
id:1
```

```
// TC-7.5-201 不传id（验证后端校验）
title:随便
category:规章制度
```

```
// TC-7.5-202 id不存在
id:9999
title:不存在的文件
```

```
// TC-7.5-203 新title与已有文件重复（id=2已有标题"反洗钱培训资料"，id=2若被TC-7.5-005改过则用原始种子数据的另一个标题）
id:1
title:反洗钱培训资料
```

```
// TC-7.5-204 category 更新为不存在的值（应报错）
id:1
category:不存在的分类XYZ
```

```
// TC-7.5-901 employee权限访问（Authorization覆盖为 {{employeeToken}}）
id:1
```

**业务规则**

1. `id` 必填，其余字段（`file`、`title`、`category`、`description`）均为可选；只更新传入的非 null 字段
2. `description` 传空字符串（`""`）将清空该字段（数据库存 NULL）；不传则保持原值
3. `title` 传空字符串不会更新（空标题无意义，后端忽略）；若传新 title 则做唯一性检查
4. 若传入 `category` 且与原值不同，**必须是 `training_category` 表中已有的类别名称**，否则返回 500；category 与原值相同则跳过校验
5. 提供 `file` 且不为空时：删除服务器上的旧物理文件（`Files.deleteIfExists`，文件不存在不报错），保存新文件（文件名格式：时间戳_原始文件名），更新 `fileName`/`filePath`/`fileType`/`fileSize`；`downloadCount` **保留原值不清零**
6. 不提供 `file`（或 `file` 为空）时：物理文件不受影响，`fileName`/`filePath`/`fileType`/`fileSize` 维持原值
7. 仅 ADMIN 和 SUPER_ADMIN 角色可调用；员工访问返回 403

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 管理员在文件管理列表点击"编辑"后弹出表单，修改字段后点击"保存"；或在详情页点击"替换文件"上传新版本 |
| **请求构造** | 使用 `FormData`：`formData.append('id', fileId)`；有改动的字段追加到 FormData；若用户选择了新文件则 `formData.append('file', newFile)`；**不要传 title/category/description 未被用户修改的字段（传 null 会被忽略，但传原值也无害）** |
| **响应处理** | 成功（code=200）：`ElMessage.success("更新成功")`，刷新文件列表或详情；失败：展示 `msg` 错误提示 |
| **注意事项** | Content-Type 必须为 `multipart/form-data`（FormData 自动设置）；替换文件操作不可逆（旧文件已从服务器删除），建议在确认弹窗中提示用户 |

**接口备注与改进建议**

- **已知限制**：替换文件时若服务器写入新文件成功但数据库更新失败（极少量并发情况），新文件已写入磁盘但记录未更新，存在孤儿文件风险（当前无事务回滚文件操作）
- **潜在改进**：将文件操作纳入事务（先写文件、数据库操作失败时同步删除新文件）；支持保留历史版本（归档旧文件路径）
- **前后端约定**：返回 `data: null` 是正常设计（操作类接口）；若前端需要更新后的最新文件信息，在收到 200 后调用 7.4（根据 id 查询单个文件）即可

---

### 7.6 删除文件（支持单条与批量） 🔐

**功能描述**: 管理员删除文件，支持单条（`ids=[1]`）和批量（`ids=[1,2,3]`）两种模式，**同时删除**物理文件和数据库记录。原 `DELETE /{id}` 已合并至本接口，统一使用 `DELETE /batch` + `BatchDeleteRequest` 格式

**接口信息**

- **请求方法**: `DELETE`
- **请求路径**: `{{baseUrl}}/api/file/batch`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN / SUPER_ADMIN

**请求Body参数 (raw JSON)**

| Key  | Value示例 | Description                             |
| ---- | --------- | --------------------------------------- |
| ids  | [1, 2, 3] | 文件ID数组（单条传 `[1]`，批量传多个）  |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": "成功删除 3 个文件"
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                                   | Body / URL                         | 预期结果                                                     |
| ---------- | ------------------------------------------ | ---------------------------------- | ------------------------------------------------------------ |
| TC-7.6-001 | 删除 TC-7.1-001 上传的文件（单条，物理文件存在） | ids=[{{uploadedFileId}}]          | 200，data含"成功"；7.4 查询同一 id 返回错误；`../files/` 中对应文件消失 |
| TC-7.6-002 | 批量删除多个已上传文件                     | ids=[{{uploadedFileId2}}, {{uploadedFileId3}}] | 200，data含"成功删除 2 个文件"；7.4 查询对应id均返回错误    |
| TC-7.6-003 | 批量删除种子数据文件（物理文件不存在）     | ids=[5, 6, 7]                      | 200，数据库记录删除；物理文件不存在时逐个静默跳过            |
| TC-7.6-101 | 删除种子数据文件（物理文件不存在，单条）   | ids=[8]                            | 200，数据库记录删除；物理文件不存在时静默跳过                |
| TC-7.6-201 | id不存在                                   | ids=[9999]                         | 错误，文件不存在                                             |
| TC-7.6-202 | 含不存在的id                               | ids=[9998, 9999]                   | 错误，msg含 `不存在`                                         |
| TC-7.6-203 | 空数组                                     | ids=[]                             | 错误，msg含 `不能为空`                                       |
| TC-7.6-901 | employee 权限访问                          | ids=[1]（Authorization 覆盖为 `{{employeeToken}}`） | 403，文件不被删除                                            |

**各测试用例 Body**

```json
// TC-7.6-001 删除单条实际上传的文件（需先执行 7.1-001）
{
  "ids": [9]
}
```

```json
// TC-7.6-002 批量删除多个已上传文件（需先执行 TC-7.1-002、TC-7.1-003）
{
  "ids": [10, 11]
}
```

```json
// TC-7.6-003 批量删除种子数据文件（物理文件不存在，静默跳过）
{
  "ids": [5, 6, 7]
}
```

```json
// TC-7.6-101 删除种子数据文件（单条，物理文件不存在）
{
  "ids": [8]
}
```

```json
// TC-7.6-201 id不存在（应报错）
{
  "ids": [9999]
}
```

```json
// TC-7.6-202 含不存在的 id（应报错）
{
  "ids": [9998, 9999]
}
```

```json
// TC-7.6-203 空数组（应报错）
{
  "ids": []
}
```

```json
// TC-7.6-901 employee 权限（应403）
// ⚠️ 需将此请求的 Authorization 覆盖为 {{employeeToken}}
{
  "ids": [1]
}
```

**业务规则**

1. 先验证所有 id 均存在（有一个不存在则整体报错，不执行任何删除）；单条删除是批量删除 `ids=[1]` 的特例
2. 验证通过后，逐个删除物理文件（`Files.deleteIfExists`），物理文件缺失时静默跳过
3. 最后批量删除数据库记录
4. 删除不可逆，无软删除或回收站机制
5. 仅 ADMIN 和 SUPER_ADMIN 角色可调用；员工访问返回 403

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 管理员点击文件行"删除"按钮（单条 `ids=[id]`）；勾选多行后点击"批量删除"（批量 `ids=[...]`） |
| **请求构造** | `DELETE /api/file/batch`，Body 格式 `{"ids": [1, 2, 3]}`；ids 来自选中行数据；需弹确认对话框 |
| **响应处理** | 成功：`ElMessage.success(res.data)`，刷新列表，清空勾选状态；失败：展示 `msg` 错误提示 |
| **注意事项** | 删除前**必须弹出确认对话框**，明确提示"将永久删除 N 个文件且无法恢复" |

---

### 7.7 查询所有文件列表 📖

**功能描述**: 不分页查询全部培训文件列表，按 `create_time DESC` 排序（最新上传排在最前）。适用于前端下拉选择框、文件导出等需要获取完整文件列表的场景

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/file/list`
- **权限**: 📖 ALL（ADMIN / SUPER_ADMIN / EMPLOYEE）

**请求参数**

无（不接受 `pageNum`/`pageSize`/`sortBy` 等分页参数）

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "id": 3,
      "title": "2024年合规培训手册",
      "fileName": "compliance_2024.pdf",
      "filePath": "files/1730000000000_compliance_2024.pdf",
      "fileType": "pdf",
      "fileSize": 2048576,
      "category": "合规培训",
      "description": "年度合规培训材料",
      "uploaderId": 1,
      "uploaderName": "超级管理员",
      "downloadCount": 12,
      "createTime": "2024-10-26 14:30:00",
      "updateTime": "2024-10-26 14:30:00"
    },
    {
      "id": 2,
      "title": "新员工入职指南",
      "fileName": "onboarding_guide.docx",
      "filePath": "files/1729000000000_onboarding_guide.docx",
      "fileType": "docx",
      "fileSize": 512000,
      "category": "入职培训",
      "description": null,
      "uploaderId": 2,
      "uploaderName": "系统管理员",
      "downloadCount": 5,
      "createTime": "2024-10-25 10:00:00",
      "updateTime": "2024-10-25 10:00:00"
    }
  ]
}
```

> 💡 **返回结构说明**：`data` 直接为文件数组（`List<TrainingFile>`），无分页包装。结果按 `create_time DESC` 排序，最新上传的文件排在最前面。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
pm.test("data 是数组", () => pm.expect(res.data).to.be.an("array"));
```

```javascript
// 权限测试（Authorization 清空或使用无效 Token）
pm.test("HTTP 401/403", () => pm.expect(pm.response.code).to.be.oneOf([401, 403]));
```

**测试用例表**

| 用例编号   | 测试场景                   | URL                      | 预期结果                                             |
| ---------- | -------------------------- | ------------------------ | ---------------------------------------------------- |
| TC-7.7-001 | 正常查询全部文件列表       | `GET /api/file/list`     | 200，data 为数组，按 create_time DESC 排序            |
| TC-7.7-002 | 验证返回字段完整性         | `GET /api/file/list`     | 200，每条记录含 id/title/fileName/fileType/category 等 |
| TC-7.7-101 | 数据库无文件时查询         | `GET /api/file/list`     | 200，data 为空数组 `[]`                               |
| TC-7.7-901 | 未登录（无Token）访问      | 不携带 Authorization     | 401/403，权限不足                                     |

**各测试用例 URL**

```
// TC-7.7-001 正常查询全部文件列表
GET {{baseUrl}}/api/file/list

// TC-7.7-002 验证返回字段完整性（同上 URL，Tests 脚本中额外检查字段）
GET {{baseUrl}}/api/file/list

// TC-7.7-101 数据库无文件时查询（需清空数据后测试）
GET {{baseUrl}}/api/file/list

// TC-7.7-901 未登录访问（移除 Authorization Header）
GET {{baseUrl}}/api/file/list
```

**业务规则**

1. 返回全部文件记录，无分页参数
2. 结果按 `create_time DESC` 固定排序（最新优先）
3. 与 7.3 分页查询（`GET /api/file/page`）职责分离：本接口用于全量获取，7.3 用于列表页分页展示
4. 所有已登录用户均可访问（ADMIN / SUPER_ADMIN / EMPLOYEE）

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 需要完整文件列表的场景：下拉选择框、文件导出、前端本地搜索等 |
| **请求构造** | 无参数，直接 `GET /api/file/list`                            |
| **响应处理** | 成功：用 `data` 数组渲染列表或填充下拉框；失败：展示 `msg`   |
| **注意事项** | 文件数量较多时考虑缓存或改用 7.3 分页接口；本接口不支持筛选  |

**接口备注与改进建议**

- **已知限制**：不支持按分类、标题等条件筛选，全部返回
- **潜在改进**：可增加 `category` 等筛选参数，按需过滤
- **前后端约定**：`data` 直接是数组而非分页对象，前端无需解析 `data.list`

---

### 7.8 按分类统计文件数量 📖

**功能描述**: 统计当前数据库中各分类的文件数量，按数量降序排列。适用于首页 Dashboard 分类卡片、文件管理页侧边栏分类导航的角标数字

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/file/category-stats`
- **权限**: 📖 ALL（所有已登录用户）
- **请求参数**: 无

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    { "category": "入职培训", "count": 1 },
    { "category": "技术文档", "count": 1 },
    { "category": "案例分析", "count": 1 },
    { "category": "业务规范", "count": 1 },
    { "category": "业务培训", "count": 1 },
    { "category": "合规培训", "count": 1 },
    { "category": "规章制度", "count": 2 }
  ]
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                           | URL                                                          | 预期结果                                                     |
| ---------- | ---------------------------------- | ------------------------------------------------------------ | ------------------------------------------------------------ |
| TC-7.8-001 | 基础查询（adminToken）             | `/api/file/category-stats`                                   | 200，返回数组，含"规章制度"（count≥2）等分类；按 count 降序排列 |
| TC-7.8-101 | 上传新文件后验证分类更新           | `/api/file/category-stats`                                   | 200，"规章制度"的 count 较基准值 +1（需先执行 TC-7.1-001 上传 `category=规章制度`） |
| TC-7.8-901 | employee 也能访问（验证 ALL 权限） | `/api/file/category-stats`，Authorization 覆盖为 `{{employeeToken}}` | 200，员工可正常获取统计数据，不返回 403                      |

**各测试用例 URL**

```
// TC-7.8-001 基础查询（adminToken）
GET {{baseUrl}}/api/file/category-stats

// TC-7.8-101 上传新文件后验证统计更新（需先执行 TC-7.1-001）
GET {{baseUrl}}/api/file/category-stats

// TC-7.8-901 employee也能访问（Authorization覆盖为 {{employeeToken}}）
GET {{baseUrl}}/api/file/category-stats
```

**业务规则**

1. 统计所有 `category` 字段的不同值及各自的记录数，按 `count DESC` 排序
2. 无参数，不支持筛选
3. 权限为 ALL，任何已登录用户均可查询
4. 若数据库为空（全部文件被删除），返回 `data: []`（空数组），不报错

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 文件管理页初次加载时调用，用于渲染分类导航侧边栏的数字角标；或首页 Dashboard 渲染分类统计图表时调用 |
| **请求构造** | `GET /api/file/category-stats`，无参数                       |
| **响应处理** | 遍历 `data` 数组，按 `category` 名渲染各分类按钮及对应数量；图表场景将 `category` 作为 x 轴标签，`count` 作为 y 轴数值 |
| **注意事项** | 本接口返回的是当前数据库快照，上传或删除文件后需重新调用刷新；所有已有类别均会返回（包括 `fileCount=0` 的分类），无需前端补零 |

**接口备注与改进建议**

- **已知限制**：不支持按时间范围筛选；只统计数量，不含文件大小等其他聚合值
- **潜在改进**：增加 `totalSize`（各分类总文件大小）字段；支持按时间范围统计（如本月新增）
- **前后端约定**：`count` 为 Integer；`category` 为数据库中实际存储的字符串值，与 7.1 上传时填写的分类保持一致（大小写敏感）

---

### 7.9 获取所有类别 📖 

**功能描述**: 获取 `training_category` 表中所有类别，按 `sort_order` 升序排列。类别列表是上传/更新文件时 `category` 字段的合法取值来源

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/category`
- **权限**: 📖 ALL（所有已登录用户）
- **请求参数**: 无

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    { "id": 1, "name": "规章制度", "description": "银行内部各类规章制度文件", "sortOrder": 1, "createTime": "2026-03-09T00:00:00.000+00:00" },
    { "id": 2, "name": "合规培训", "description": "合规法规相关培训资料",   "sortOrder": 2, "createTime": "2026-03-09T00:00:00.000+00:00" },
    { "id": 3, "name": "业务规范", "description": "各业务线操作规范文件",   "sortOrder": 3, "createTime": "2026-03-09T00:00:00.000+00:00" }
  ]
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号   | 测试场景                           | URL                                                       | 预期结果                                                     |
| ---------- | ---------------------------------- | --------------------------------------------------------- | ------------------------------------------------------------ |
| TC-7.9-001 | 基础查询，返回全部7个种子类别      | `/api/category`                                           | 200，data 为 array，length=7，含 `规章制度`，按 sortOrder 升序 |
| TC-7.9-901 | employee Token 访问（验证ALL权限） | `/api/category`，Authorization 覆盖为 `{{employeeToken}}` | 200，正常返回列表                                            |

**各测试用例 URL**

```
// TC-7.9-001 基础查询（adminToken）
GET {{baseUrl}}/api/category

// TC-7.9-901 employee也能访问（Authorization覆盖为 {{employeeToken}}）
GET {{baseUrl}}/api/category
```

**业务规则**

1. 返回 `training_category` 表中所有类别，无分页、无筛选
2. 按 `sort_order` 升序排列，`sort_order` 相同时按 `id` 升序
3. 权限为 ALL，任何已登录用户均可查询
4. 包含文件数量为 0 的类别（LEFT JOIN 保证不漏报）

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 文件上传/更新页面加载时调用，填充 `category` 下拉框；类别管理页面初始化时调用 |
| **请求构造** | `GET /api/category`，无参数                                  |
| **响应处理** | 遍历 `data` 数组，以 `name` 作为下拉选项值；后端已按 `sortOrder` 排好序，无需前端再排 |
| **注意事项** | 此列表是上传/更新文件时 `category` 字段的合法取值来源；前端应以此列表渲染下拉框，避免用户输入不存在的分类名 |

**接口备注与改进建议**

- **已知限制**：无分页、不支持按名称搜索；类别数量较少时无影响
- **潜在改进**：增加 `fileCount` 字段，减少前端需额外调用 7.8 才能获取各类别文件数量

---

### 7.10 新建类别 🔐 

**功能描述**: 新建文件类别，新建后该类别名称即可在 7.1/7.5 的 `category` 字段中使用

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/category`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN / SUPER_ADMIN

**请求 Body（JSON）**

| 字段        | 类型    | 必填 | 说明                               |
| ----------- | ------- | ---- | ---------------------------------- |
| name        | String  | ✅    | 类别名称，全局唯一，不超过 50 字符 |
| description | String  | ❌    | 类别描述，不超过 200 字符          |
| sortOrder   | Integer | ❌    | 排序权重，默认 0，越小越靠前       |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "新建类别成功",
  "data": { "id": 8, "name": "操作手册", "description": "各岗位标准操作手册文档", "sortOrder": 8, "createTime": null, "updateTime": null }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号    | 测试场景                              | URL             | 请求 Body                                               | 预期结果                                  |
| ----------- | ------------------------------------- | --------------- | ------------------------------------------------------- | ----------------------------------------- |
| TC-7.10-001 | 新建完整参数类别                      | `/api/category` | `{"name":"操作手册","description":"...","sortOrder":8}` | 200，id已分配，`{{newCategoryId}}` 被保存 |
| TC-7.10-002 | 新建仅必填（无description/sortOrder） | `/api/category` | `{"name":"临时测试类"}`                                 | 200，sortOrder 默认 0                     |
| TC-7.10-201 | 名称已存在                            | `/api/category` | `{"name":"规章制度"}`                                   | 500，msg 含 `已存在`                      |
| TC-7.10-202 | name 为空/缺少                        | `/api/category` | `{"description":"xxx"}`                                 | 500，msg 含 `不能为空`                    |
| TC-7.10-901 | employee 权限（应403）                | `/api/category` | `{"name":"xxx"}`                                        | 403                                       |

**各测试用例 Body**

```json
// TC-7.10-001 新建完整参数类别（adminToken）
{
  "name": "操作手册",
  "description": "各岗位标准操作手册文档",
  "sortOrder": 8
}
```

```json
// TC-7.10-002 仅必填 name（无 description / sortOrder）
{
  "name": "临时测试类"
}
```

```json
// TC-7.10-201 名称已存在（应报错）
{
  "name": "规章制度"
}
```

```json
// TC-7.10-202 name 为空 / 缺少（应报错）
{
  "description": "xxx"
}
```

```json
// TC-7.10-901 employee 权限（应403）
// ⚠️ 需将此请求的 Authorization 覆盖为 {{employeeToken}}
{
  "name": "xxx"
}
```

**业务规则**

1. `name` 为必填，不能为空，且全局唯一（大小写敏感）
2. `description` 可不传，默认 NULL
3. `sortOrder` 可不传，默认 0
4. 新建成功后返回完整类别对象（含 `id`、`createTime`）
5. 仅 ADMIN / SUPER_ADMIN 可调用

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 类别管理页面点击"新建类别"按钮，填写表单后提交               |
| **请求构造** | `POST /api/category`，Body 为 JSON，`Content-Type: application/json` |
| **响应处理** | 成功：`ElMessage.success("新建成功")`，刷新类别列表（7.9）；失败：展示 `msg` 错误提示 |
| **注意事项** | 新建后的类别名称可立即用于 7.1/7.5 的 `category` 字段；`{{newCategoryId}}` 由 Tests 脚本自动保存，供 7.11/7.12 依赖 |

**接口备注与改进建议**

- **已知限制**：不支持批量新建
- **前后端约定**：`name` 唯一性由后端校验；新建成功后前端需刷新 7.9 类别下拉框以包含新类别

---

### 7.11 更新类别 🔐 

**功能描述**: 更新类别信息，支持重命名；重命名时自动级联更新所有关联文件的 `category` 字段

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/category/{id}`
- **Content-Type**: `application/json`
- **权限**: 🔐 ADMIN / SUPER_ADMIN

**请求 Body（JSON，所有字段均为可选）**

| 字段        | 类型    | 说明                                         |
| ----------- | ------- | -------------------------------------------- |
| name        | String  | 新名称，若与原名相同则跳过级联；留空则不修改 |
| description | String  | 新描述；传空字符串 `""` 则清空               |
| sortOrder   | Integer | 新排序权重                                   |

> **⚠️ 级联更新说明**：修改 `name` 时，系统会自动将 `training_file` 表中所有 `category = 旧名称` 的记录更新为新名称，保证文件归类不丢失。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号    | 测试场景                                | URL                               | 请求 Body                      | 预期结果                                |
| ----------- | --------------------------------------- | --------------------------------- | ------------------------------ | --------------------------------------- |
| TC-7.11-001 | 重命名新建的类别（`{{newCategoryId}}`） | `/api/category/{{newCategoryId}}` | `{"name":"操作手册-已更名"}`   | 200，msg含成功；再调7.3按新名查询有结果 |
| TC-7.11-002 | 仅更新 description                      | `/api/category/{{newCategoryId}}` | `{"description":"新描述文字"}` | 200，msg含成功                          |
| TC-7.11-003 | 清空 description                        | `/api/category/{{newCategoryId}}` | `{"description":""}`           | 200，再调7.9验证description为null       |
| TC-7.11-201 | id不存在                                | `/api/category/99999`             | `{"name":"xxx"}`               | 500，msg含不存在                        |
| TC-7.11-202 | 新名称与其他已有类别重复                | `/api/category/{{newCategoryId}}` | `{"name":"规章制度"}`          | 500，msg含已存在                        |
| TC-7.11-901 | employee 权限（应403）                  | `/api/category/{{newCategoryId}}` | `{"name":"xxx"}`               | 403                                     |

> **级联验证步骤（TC-7.11-001 后手动执行）**：
>
> 1. 调用 `GET /api/file/page?category=操作手册-已更名`，若 TC-7.10-001 的类别曾给某文件使用，则返回中应有对应文件。
> 2. 调用 `GET /api/file/page?category=操作手册`，结果应为空（旧名已迁移）。

**各测试用例 URL**

```
// TC-7.11-001 / 002 / 003 / 202 / 901
PUT {{baseUrl}}/api/category/{{newCategoryId}}

// TC-7.11-201 id不存在
PUT {{baseUrl}}/api/category/99999
```

**各测试用例 Body**

```json
// TC-7.11-001 重命名类别（adminToken）
{
  "name": "操作手册-已更名"
}
```

```json
// TC-7.11-002 仅更新 description
{
  "description": "新描述文字"
}
```

```json
// TC-7.11-003 清空 description
{
  "description": ""
}
```

```json
// TC-7.11-201 id 不存在（应报错）—— URL 改为 /api/category/99999
{
  "name": "xxx"
}
```

```json
// TC-7.11-202 新名称与已有类别重复（应报错）
{
  "name": "规章制度"
}
```

```json
// TC-7.11-901 employee 权限（应403）
// ⚠️ 需将此请求的 Authorization 覆盖为 {{employeeToken}}
{
  "name": "xxx"
}
```

**业务规则**

1. 路径参数 `id` 对应的类别必须存在，否则返回 500
2. Body 中所有字段均为可选，未传字段保持原值不变
3. `name` 若与原名相同不触发级联；若修改则自动将 `training_file.category = 旧名` 的所有记录更新为新名
4. `description` 传空字符串 `""` 时清空为 NULL
5. 仅 ADMIN / SUPER_ADMIN 可调用

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 类别管理页面点击某行"编辑"按钮，修改后点击"保存"             |
| **请求构造** | `PUT /api/category/{id}`，Body 仅含需要修改的字段；`id` 来自类别列表行数据 |
| **响应处理** | 成功：`ElMessage.success("更新成功")`，刷新类别列表；若发生重命名，文件列表 category 由后端级联更新，前端刷新列表即可 |
| **注意事项** | 级联更新在同一事务内完成，前端无需额外操作                   |

**接口备注与改进建议**

- **已知限制**：不支持拖拽调整 `sortOrder`，需手动输入数字
- **已实现**：重命名级联通过 `UPDATE training_file SET category=新名 WHERE category=旧名` 实现，与类别更新在同一事务中

---

### 7.12 删除类别 🔐

**功能描述**: 删除指定类别；若该类别下仍有文件则拒绝删除

**接口信息**

- **请求方法**: `DELETE`
- **请求路径**: `{{baseUrl}}/api/category/{id}`
- **权限**: 🔐 ADMIN / SUPER_ADMIN

**业务规则**

- 若该类别下存在文件（`training_file.category = 该类别名`），**拒绝删除**，返回 500 并提示文件数量。
- 需先将属于该类别的文件移动（通过 7.5 更新文件分类）至其他类别，再执行删除。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{employeeToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务失败", () => pm.expect(res.code).to.not.equal(200));
```

**测试用例表**

| 用例编号    | 测试场景                                                     | URL                               | 预期结果                          |
| ----------- | ------------------------------------------------------------ | --------------------------------- | --------------------------------- |
| TC-7.12-001 | 删除空类别（`{{newCategoryId}}`，即 TC-7.10/7.11 新建的类别，无文件） | `/api/category/{{newCategoryId}}` | 200，msg含成功；再调7.8确认已消失 |
| TC-7.12-101 | 删除有文件的种子数据类别（id=1，规章制度，有2个文件）        | `/api/category/1`                 | 500，msg含 `文件` 及数量          |
| TC-7.12-201 | id不存在                                                     | `/api/category/99999`             | 500，msg含不存在                  |
| TC-7.12-901 | employee 权限（应403）                                       | `/api/category/1`                 | 403                               |

**各测试用例 URL**

```
// TC-7.12-001 删除空类别（adminToken）
DELETE {{baseUrl}}/api/category/{{newCategoryId}}

// TC-7.12-101 删除有文件的类别id=1（应报错）
DELETE {{baseUrl}}/api/category/1

// TC-7.12-201 id不存在（应报错）
DELETE {{baseUrl}}/api/category/99999

// TC-7.12-901 employee权限（Authorization覆盖为 {{employeeToken}}，应403）
DELETE {{baseUrl}}/api/category/1
```

**前端集成说明**

| 场景             | 说明                                                         |
| ---------------- | ------------------------------------------------------------ |
| **类别选择器**   | 文件上传/更新页面 category 字段改为下拉框，数据源来自 `GET /api/category` |
| **类别管理页面** | 管理员专属页面，展示全部类别列表，支持新建、重命名、调整排序、删除 |
| **删除前检查**   | 前端点击删除前，可先调 `GET /api/file/category-stats` 查询该类别的文件数，若 > 0 则弹确认框提示先移动文件 |
| **重命名级联**   | 重命名类别后无需手动刷新文件列表，后端已自动级联更新         |

**接口备注与改进建议**

- **已知限制**：删除前必须手动将文件迁移至其他类别（通过 7.5 更新文件分类），无法同时迁移并删除
- **安全考虑**：后端拒绝删除有文件的类别，防止文件丢失分类归属；前端建议在删除按钮旁展示该类别文件数（来自 7.8），若 > 0 则禁用删除按钮或提示先移动文件

## 八、管理员管理模块 (AdminController)

**Controller文件**: `com.example.controller.AdminController`  
**模块说明**: 超级管理员对管理员账号进行全生命周期管理（增删改查、密码重置、状态切换）  
**权限说明**:

- 🔐 本模块所有接口均需要 **SUPER_ADMIN** 权限（超级管理员专属）
- 普通管理员（isSuper=0）访问任何接口均返回 403

**二次验证机制（后端自动检测）**

| 操作接口                               | 目标为普通管理员 (isSuper=0) | 目标为超级管理员 (isSuper=1)                   |
| -------------------------------------- | ---------------------------- | ---------------------------------------------- |
| PUT `/update` — 更新信息（含状态切换） | 无需额外参数，直接操作       | Body 中必须附带 `verifyPassword`（操作者密码） |
| DELETE `/{id}` — 删除                  | 无需额外参数，直接操作       | Body 中必须附带 `verifyPassword`（操作者密码） |
| PUT `/reset-password/{id}` — 重置密码  | 无需额外参数，直接操作       | Body 中必须附带 `verifyPassword`（操作者密码） |

> 🔒 **operatorId 安全说明**：操作者身份由后端从 JWT Token 自动提取，Body 中传入 `operatorId` 字段将被完全忽略，防止身份伪造。

### 8.1 分页查询管理员列表 🔐 

**功能描述**: 分页查询管理员列表，支持按 `name`（姓名模糊）、`username`（用户名模糊）、`status`（状态精确）、`isSuper`（是否超管精确）四个条件过滤。结果按 `is_super DESC, id ASC` 排序（超级管理员排在前面）

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/admin/page`
- **权限**: 🔐 SUPER_ADMIN

**请求参数 (Query String)**

| 参数名   | 类型    | 是否必填 | 默认值 | 说明                                                         |
| -------- | ------- | -------- | ------ | ------------------------------------------------------------ |
| pageNum  | Integer | 否       | 1      | 当前页码，从 1 开始                                          |
| pageSize | Integer | 否       | 10     | 每页条数                                                     |
| name     | String  | 否       | —      | 姓名模糊查询（LIKE `%keyword%`）                             |
| username | String  | 否       | —      | 用户名模糊查询（如 `admin` 可匹配 admin、superadmin）        |
| status   | String  | 否       | —      | 状态精确匹配：`ACTIVE` / `INACTIVE`                          |
| isSuper  | Integer | 否       | —      | 是否超级管理员精确匹配：`0`=只看普通管理员，`1`=只看超级管理员 |
| sortBy   | String  | 否       | —      | 排序字段: id, username, name, status, isSuper。默认 is_super DESC, id ASC |
| sortOrder | String  | 否       | desc   | 排序方向: asc / desc                                         |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "pageNum": 1,
    "pageSize": 10,
    "total": 5,
    "pages": 1,
    "list": [
      {
        "id": 1,
        "username": "superadmin",
        "name": "超级管理员",
        "phone": "13800000000",
        "email": "superadmin@bank.com",
        "avatar": null,
        "isSuper": 1,
        "status": "ACTIVE",
        "role": "ADMIN"
      },
      {
        "id": 2,
        "username": "admin",
        "name": "系统管理员",
        "phone": "13800138000",
        "email": "562596639ly@gmail.com",
        "avatar": null,
        "isSuper": 0,
        "status": "ACTIVE",
        "role": "ADMIN"
      }
    ]
  }
}
```

> 💡 **返回结构说明**：`data` 为 PageInfo 分页对象；`list` 结果按 `is_super DESC, id ASC` 排序，超级管理员排在最前。`password` 字段由 `@JsonProperty(access = WRITE_ONLY)` 保护，永远不出现在响应中；`isSuper` 为整数（0=普通，1=超管），不是布尔值。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务 500", () => pm.expect(res.code).to.equal(500));
```

**测试用例表**

| 用例编号   | 测试场景                     | URL关键参数                                          | 预期结果                                                |
| ---------- | ---------------------------- | ---------------------------------------------------- | ------------------------------------------------------- |
| TC-8.1-001 | 基础分页（不带过滤条件）     | `pageNum=1&pageSize=10`                              | 200，total≥5，list有序（超管在前），无password字段      |
| TC-8.1-002 | 按 name 模糊查询             | `name=管理员&pageNum=1&pageSize=10`                  | 200，list中所有记录 name 含"管理员"                     |
| TC-8.1-003 | 按 username 模糊查询         | `username=admin&pageNum=1&pageSize=10`               | 200，同时匹配 admin、superadmin、superadmin_inactive 等 |
| TC-8.1-004 | 按 status=ACTIVE 过滤        | `status=ACTIVE&pageNum=1&pageSize=10`                | 200，list中无INACTIVE记录（id=4,5不出现）               |
| TC-8.1-005 | 按 status=INACTIVE 过滤      | `status=INACTIVE&pageNum=1&pageSize=10`              | 200，list中全为INACTIVE记录（至少id=4,5这2条）          |
| TC-8.1-006 | 多条件组合过滤               | `username=admin&status=ACTIVE&pageNum=1&pageSize=10` | 200，只返回username含admin且status=ACTIVE的记录         |
| TC-8.1-007 | 只查超级管理员（isSuper=1）  | `isSuper=1&pageNum=1&pageSize=10`                    | 200，list中所有记录 isSuper=1（至少 id=1,4 这2条）      |
| TC-8.1-008 | 只查普通管理员（isSuper=0）  | `isSuper=0&pageNum=1&pageSize=10`                    | 200，list中所有记录 isSuper=0，无超级管理员             |
| TC-8.1-101 | pageNum超出总页数            | `pageNum=999&pageSize=10`                            | 200，list=[]，total不变，pages正常                      |
| TC-8.1-102 | pageSize=1 分页验证          | `pageNum=1&pageSize=1`                               | 200，list.length=1，total≥5，pages≥5                    |
| TC-8.1-103 | pageNum=0（低于@Min(1)）     | `pageNum=0&pageSize=10`                              | 400，参数校验失败                                       |
| TC-8.1-104 | pageNum=-1（负数）           | `pageNum=-1&pageSize=10`                             | 400，参数校验失败                                       |
| TC-8.1-105 | pageSize=201（超过@Max(200)）| `pageSize=201`                                       | 400，参数校验失败                                       |
| TC-8.1-901 | 普通管理员（adminToken）访问 | Authorization覆盖为`{{adminToken}}`                  | 403权限不足                                             |

**各测试用例 URL**

```
// TC-8.1-001 基础分页
GET {{baseUrl}}/api/admin/page?pageNum=1&pageSize=10

// TC-8.1-002 按 name 模糊查询
GET {{baseUrl}}/api/admin/page?pageNum=1&pageSize=10&name=管理员

// TC-8.1-003 按 username 模糊查询
GET {{baseUrl}}/api/admin/page?pageNum=1&pageSize=10&username=admin

// TC-8.1-004 按 status=ACTIVE 过滤
GET {{baseUrl}}/api/admin/page?pageNum=1&pageSize=10&status=ACTIVE

// TC-8.1-005 按 status=INACTIVE 过滤
GET {{baseUrl}}/api/admin/page?pageNum=1&pageSize=10&status=INACTIVE

// TC-8.1-006 多条件组合过滤
GET {{baseUrl}}/api/admin/page?pageNum=1&pageSize=10&username=admin&status=ACTIVE

// TC-8.1-007 只查超级管理员
GET {{baseUrl}}/api/admin/page?pageNum=1&pageSize=10&isSuper=1

// TC-8.1-008 只查普通管理员
GET {{baseUrl}}/api/admin/page?pageNum=1&pageSize=10&isSuper=0

// TC-8.1-101 超出范围的页码
GET {{baseUrl}}/api/admin/page?pageNum=999&pageSize=10

// TC-8.1-102 pageSize=1 分页验证
GET {{baseUrl}}/api/admin/page?pageNum=1&pageSize=1

// TC-8.1-103 pageNum=0（@Min(1)校验）
GET {{baseUrl}}/api/admin/page?pageNum=0&pageSize=10

// TC-8.1-104 pageNum=-1（负数）
GET {{baseUrl}}/api/admin/page?pageNum=-1&pageSize=10

// TC-8.1-105 pageSize=201（@Max(200)校验）
GET {{baseUrl}}/api/admin/page?pageSize=201

// TC-8.1-901 普通管理员访问（Authorization 覆盖为 {{adminToken}}）
GET {{baseUrl}}/api/admin/page?pageNum=1&pageSize=10
```

**业务规则**

1. 所有筛选条件均为可选，不传则返回全部管理员（分页）
2. `name` 和 `username` 为 LIKE 模糊匹配（`%keyword%`）；`status`、`isSuper` 为精确匹配（`status` 大小写敏感；`isSuper` 为整数 0/1）
3. 结果按 `is_super DESC, id ASC` 排序（超管在前，同级按 id 升序）
4. `password` 字段由 `@JsonProperty(access = WRITE_ONLY)` 保护，永远不出现在响应中
5. `pageNum` 超出总页数时返回空 `list`，不报错；`total`、`pages` 仍为真实统计值
6. 默认 `pageNum=1`，`pageSize=10`，可通过 URL 参数任意覆盖
7. `pageNum` 受 `@Min(1)` 校验，`pageSize` 受 `@Max(200)` 校验，不合法参数返回 400

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 管理员管理页面初始化时；搜索框内容变更时（建议防抖 300ms）；分页页码或每页条数切换时 |
| **请求构造** | 将 pageNum/pageSize/name/username/status/isSuper 以 Query String 形式拼接；空值条件不传（不要传 `name=`）；`isSuper` 用下拉框绑定（全部/超管/普通）时传对应整数值 |
| **响应处理** | 成功：渲染分页表格，展示 `total` 总数和分页控件；失败：展示 `msg` 错误提示 |
| **注意事项** | `isSuper=1` 时前端展示"超管"徽章；`status` 建议用彩色标签（ACTIVE=绿色，INACTIVE=灰色）；`avatar` 为 null 时显示默认头像 |

**接口备注与改进建议**

- **已知限制**：不支持按 `createTime`/`updateTime` 排序
- **潜在改进**：增加 `sortBy` 支持多字段排序

---

### 8.2 根据ID查询管理员 🔐

**功能描述**: 根据管理员 ID 精确查询管理员信息。常用于编辑表单的数据填充、或在修改前核对目标

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/admin/{id}`
- **权限**: 🔐 SUPER_ADMIN

**请求参数 (Path Variable)**

| 参数名 | 类型    | 是否必填 | 说明                           |
| ------ | ------- | -------- | ------------------------------ |
| id     | Integer | 是       | 管理员 ID，种子数据可用 id=1~5 |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "id": 2,
    "username": "admin",
    "name": "系统管理员",
    "phone": "13800138000",
    "email": "562596639ly@gmail.com",
    "avatar": null,
    "isSuper": 0,
    "status": "ACTIVE",
    "role": "ADMIN"
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务 500", () => pm.expect(res.code).to.equal(500));
```

**测试用例表**

| 用例编号   | 测试场景                     | URL                                                   | 预期结果                                                     |
| ---------- | ---------------------------- | ----------------------------------------------------- | ------------------------------------------------------------ |
| TC-8.2-001 | 查询普通管理员（id=2）       | `/api/admin/2`                                        | 200，username=admin，isSuper=0，无password字段               |
| TC-8.2-002 | 查询超级管理员（id=1）       | `/api/admin/1`                                        | 200，username=superadmin，isSuper=1                          |
| TC-8.2-003 | 查询INACTIVE管理员（id=4）   | `/api/admin/4`                                        | 200，username=superadmin_inactive，status=INACTIVE，isSuper=1 |
| TC-8.2-201 | id不存在                     | `/api/admin/9999`                                     | 错误，Admin not found                                        |
| TC-8.2-901 | 普通管理员（adminToken）访问 | `/api/admin/2`（Authorization覆盖为`{{adminToken}}`） | 403权限不足                                                  |

**各测试用例 URL**

```
// TC-8.2-001 查询普通管理员（id=2）
GET {{baseUrl}}/api/admin/2

// TC-8.2-002 查询超级管理员（id=1）
GET {{baseUrl}}/api/admin/1

// TC-8.2-003 查询INACTIVE管理员（id=4）
GET {{baseUrl}}/api/admin/4

// TC-8.2-201 id不存在
GET {{baseUrl}}/api/admin/9999

// TC-8.2-901 普通管理员访问（Authorization 覆盖为 {{adminToken}}）
GET {{baseUrl}}/api/admin/2
```

**业务规则**

1. `id` 为必填路径参数；不存在时返回业务错误
2. `password` 字段由 `@JsonProperty(access = WRITE_ONLY)` 保护，不出现在响应中
3. INACTIVE 状态的管理员依然可以查询到（状态不影响查询）
4. `isSuper` 为整数类型（0 或 1），不是布尔值

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 点击"编辑"按钮时，通过行数据的 id 获取最新完整信息填充表单   |
| **请求构造** | `GET /api/admin/{id}`，id 来自列表数据                       |
| **响应处理** | 成功：用 `data` 填充编辑表单；失败：展示 `msg` 错误提示并关闭编辑面板 |
| **注意事项** | 建议每次打开编辑表单时重新请求，避免复用列表缓存导致展示陈旧数据 |

**接口备注与改进建议**

- **已知限制**：不支持批量 ID 查询；需要多条记录时使用 8.1 分页接口
- **前后端约定**：`isSuper` 整数（0/1），不是布尔值；`status` 大写字符串

---

### 8.3 添加管理员 🔐 

**功能描述**: 新增管理员账号，支持添加普通管理员（isSuper=0）和超级管理员（isSuper=1）。密码以明文传入，后端 BCrypt 加密存储；用户名全局唯一

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/admin/add`
- **Content-Type**: `application/json`
- **权限**: 🔐 SUPER_ADMIN

**请求Body参数 (JSON)**

| 参数名   | 类型    | 是否必填 | 默认值 | 说明                                               |
| -------- | ------- | -------- | ------ | -------------------------------------------------- |
| username | String  | **是**   | —      | 登录用户名，全局唯一                               |
| password | String  | **是**   | —      | 初始密码（明文，后端 BCrypt 加密存储），建议 ≥6 位 |
| name     | String  | **是**   | —      | 姓名/显示名称                                      |
| phone    | String  | 否       | null   | 手机号                                             |
| email    | String  | 否       | null   | 电子邮箱                                           |
| avatar   | String  | 否       | null   | 头像 URL                                           |
| isSuper  | Integer | 否       | 0      | 是否超级管理员：0=普通，1=超管                     |
| status   | String  | 否       | ACTIVE | 初始状态：ACTIVE / INACTIVE                        |

> 💡 **AddResponse 说明**：添加成功后 `data` 返回新管理员的 `id`。Tests 脚本可直接从 `res.data` 取得新 id 并存入环境变量，无需额外回查。

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": 7
}
```

> 💡 **返回结构说明**：`data` 返回新管理员的自增主键 `id`（整数）。`password` 字段由 `@JsonProperty(access = WRITE_ONLY)` 保护，不出现在响应中。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务 500", () => pm.expect(res.code).to.equal(500));
```

**测试用例表**

| 用例编号   | 测试场景                     | Body关键字段                                                 | 预期结果                                                     |
| ---------- | ---------------------------- | ------------------------------------------------------------ | ------------------------------------------------------------ |
| TC-8.3-001 | 添加普通管理员（全字段）     | username=testadmin_normal_001, password=admin123456, name=普通测试管理员, isSuper=0 | 200，data 不为 null（返回新id），data 为整数；自动存 `{{newNormalAdminId}}` |
| TC-8.3-002 | 添加超级管理员               | username=testadmin_super_001, password=admin123456, name=超管测试账号, isSuper=1 | 200，data 为新id整数；自动存 `{{newSuperAdminId}}`           |
| TC-8.3-003 | 仅必填字段（最小参数）       | username=testadmin_min, password=654321, name=最小参数测试   | 200：data 返回新id整数                                       |
| TC-8.3-101 | 用户名重复                   | username=superadmin（已存在），password=admin123456, name=重复测试 | 错误，用户名已存在                                           |
| TC-8.3-201 | 缺少 username                | password=admin123456, name=缺少用户名测试                    | 错误，用户名不能为空                                         |
| TC-8.3-202 | 缺少 password                | username=testadmin_nopwd, name=缺少密码测试                  | 错误，密码不能为空                                           |
| TC-8.3-203 | 缺少 name                    | username=testadmin_noname, password=admin123456              | 错误，姓名不能为空                                           |
| TC-8.3-901 | 普通管理员（adminToken）访问 | Authorization覆盖为`{{adminToken}}`，任意合法Body            | 403权限不足                                                  |

**各测试用例 Body**

```json
// TC-8.3-001 添加普通管理员（全字段）
{
  "username": "testadmin_normal_001",
  "password": "admin123456",
  "name": "普通测试管理员",
  "phone": "13900001001",
  "email": "testadmin_normal@bank.com",
  "isSuper": 0,
  "status": "ACTIVE"
}
```

```json
// TC-8.3-002 添加超级管理员
{
  "username": "testadmin_super_001",
  "password": "admin123456",
  "name": "超管测试账号",
  "phone": "13900001002",
  "email": "testadmin_super@bank.com",
  "isSuper": 1,
  "status": "ACTIVE"
}
```

```json
// TC-8.3-003 最小必填（只传 username/password/name）
{
  "username": "testadmin_min",
  "password": "654321",
  "name": "最小参数测试"
}
```

```json
// TC-8.3-101 用户名重复（使用已存在的 superadmin）
{
  "username": "superadmin",
  "password": "admin123456",
  "name": "重复用户名测试"
}
```

```json
// TC-8.3-201 缺少 username
{
  "password": "admin123456",
  "name": "缺少用户名"
}
```

```json
// TC-8.3-202 缺少 password
{
  "username": "testadmin_nopwd",
  "name": "缺少密码"
}
```

```json
// TC-8.3-203 缺少 name
{
  "username": "testadmin_noname",
  "password": "admin123456"
}
```

```json
// TC-8.3-901 权限测试（Authorization 覆盖为 {{adminToken}}）
{
  "username": "testadmin_perm",
  "password": "admin123456",
  "name": "权限测试账号"
}
```

**业务规则**

1. `username`、`password`、`name` 为必填；其余字段均有默认值：`isSuper=0`，`status=ACTIVE`，`role=ADMIN`
2. `username` 全局唯一，重复时返回业务错误 "用户名已存在"
3. `password` 以明文传入，后端使用 BCrypt 加密后存储；响应中永远不返回 password 字段
4. `isSuper=1` 赋予超级管理员权限（可访问本模块所有接口）
5. 添加成功后 `data` 返回新管理员的自增主键 id（整数），可直接存入环境变量。`password` 字段由 `@JsonProperty(access=WRITE_ONLY)` 保护，不出现在响应中

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 超级管理员点击"新增管理员"，填写表单并提交后触发             |
| **请求构造** | JSON body 含 username/password/name/phone/email/isSuper；**不要传 operatorId 或 role** |
| **响应处理** | 成功（code=200）：`ElMessage.success("添加成功")`，关闭对话框并刷新 8.1 列表；失败：展示 `msg`（如"用户名已存在"） |
| **注意事项** | 前端建议密码长度 ≥6 位；isSuper 字段用切换开关；添加 isSuper=1 时建议前端二次确认（赋最高权限） |

**接口备注与改进建议**

- **已实现**：`insert` SQL 配置 `@Options(useGeneratedKeys=true, keyProperty="id")`，新 id 已写回 admin 对象；Controller 返回 `Result.success(admin.getId())`，前端从 `res.data` 取得新 id
- **前后端约定**：password 字段 `@JsonProperty(access=WRITE_ONLY)`，前端传入有效，后端响应无效

---

### 8.4 更新管理员信息 🔐 

**功能描述**: 更新管理员的姓名、手机号、邮箱、头像及账号状态（ACTIVE/INACTIVE）。目标为超级管理员（isSuper=1）时，**无论修改任何字段**，均需在 Body 中提供操作者自身密码（`verifyPassword`）进行二次验证

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/admin/update`
- **Content-Type**: `application/json`
- **权限**: 🔐 SUPER_ADMIN

**请求Body参数 (JSON)**

| 参数名         | 类型    | 是否必填             | 说明                                                         |
| -------------- | ------- | -------------------- | ------------------------------------------------------------ |
| id             | Integer | **是**               | 目标管理员 ID                                                |
| name           | String  | 否                   | 姓名（不传则不更新）                                         |
| phone          | String  | 否                   | 手机号（不传则不更新）                                       |
| email          | String  | 否                   | 电子邮箱（不传则不更新）                                     |
| avatar         | String  | 否                   | 头像 URL（不传则不更新）                                     |
| status         | String  | 否                   | 账号状态：`ACTIVE`（启用）/ `INACTIVE`（禁用）；不传则不更新 |
| verifyPassword | String  | **目标为超管时必填** | 操作者（当前登录超级管理员）自身的登录密码                   |

> 🔒 **operatorId 安全说明**：操作者 id 由后端从 JWT Token 自动提取，Body 中传入 `operatorId` 将被完全忽略。

**返回数据结构**

```json
{
  "code": 200,
  "msg": "更新管理员成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务 500", () => pm.expect(res.code).to.equal(500));
```

**测试用例表**

| 用例编号   | 测试场景                                         | Body关键字段                                             | 预期结果                                     |
| ---------- | ------------------------------------------------ | -------------------------------------------------------- | -------------------------------------------- |
| TC-8.4-001 | 更新普通管理员信息（id=3，无需verifyPassword）   | id=3, name=张经理（已更新）, phone=13988880001           | 200，回查 id=3 确认 name/phone 已变更        |
| TC-8.4-002 | 更新超级管理员信息（id=4，需要verifyPassword）   | id=4, name=启用前备注, verifyPassword=admin              | 200，二次验证通过，回查 id=4 name 已更新     |
| TC-8.4-003 | 仅传 id（no-op验证）                             | id=3（其他字段不传）                                     | 200，不报错；回查 id=3 所有字段无变化        |
| TC-8.4-004 | 禁用普通管理员（id=3，无需verifyPassword）       | id=3, status=INACTIVE                                    | 200，回查 id=3 status=INACTIVE               |
| TC-8.4-005 | 启用已禁用普通管理员（id=5）                     | id=5, status=ACTIVE                                      | 200，回查 id=5 status=ACTIVE                 |
| TC-8.4-006 | 启用已禁用超级管理员（id=4，需要verifyPassword） | id=4, status=ACTIVE, verifyPassword=admin                | 200，二次验证通过，回查 id=4 status=ACTIVE   |
| TC-8.4-007 | 禁用超级管理员（id=4，超管数≥2）                 | id=4, status=INACTIVE, verifyPassword=admin              | 200，二次验证通过，回查 id=4 status=INACTIVE |
| TC-8.4-101 | 更新超管但不传 verifyPassword                    | id=4, name=未验证更新                                    | 错误，此操作需要输入您的密码进行验证         |
| TC-8.4-102 | 更新超管但 verifyPassword 错误                   | id=4, name=密码错误测试, verifyPassword=wrongpwd         | 错误，密码错误，操作取消                     |
| TC-8.4-103 | status 值无效                                    | id=3, status=DISABLED                                    | 错误，状态只能为 ACTIVE 或 INACTIVE          |
| TC-8.4-104 | 禁用最后一个超级管理员                           | id=唯一超管ID, status=INACTIVE, verifyPassword=admin     | 错误，不能禁用最后一个超级管理员             |
| TC-8.4-201 | id不存在                                         | id=9999, name=不存在测试                                 | 错误，管理员不存在                           |
| TC-8.4-202 | 缺少 id 字段                                     | name=无id测试（无id字段）                                | 错误，管理员ID不能为空                       |
| TC-8.4-901 | 普通管理员（adminToken）访问                     | Authorization覆盖为`{{adminToken}}`，id=3, name=权限测试 | 403权限不足                                  |

**各测试用例 Body**

```json
// TC-8.4-001 更新普通管理员（id=3，manager01，无需verifyPassword）
{
  "id": 3,
  "name": "张经理（已更新）",
  "phone": "13988880001",
  "email": "zhang_updated@bank.com"
}
```

```json
// TC-8.4-002 更新超级管理员（id=4，superadmin_inactive，verifyPassword=admin）
{
  "id": 4,
  "name": "启用前备注",
  "verifyPassword": "admin"
}
```

```json
// TC-8.4-003 仅传 id（no-op，其他字段全不传）
{
  "id": 3
}
```

```json
// TC-8.4-004 禁用普通管理员（id=3，无需verifyPassword）
{
  "id": 3,
  "status": "INACTIVE"
}
```

```json
// TC-8.4-005 启用已禁用普通管理员（id=5）
{
  "id": 5,
  "status": "ACTIVE"
}
```

```json
// TC-8.4-006 启用已禁用超级管理员（id=4，需要verifyPassword）
{
  "id": 4,
  "status": "ACTIVE",
  "verifyPassword": "admin"
}
```

```json
// TC-8.4-007 禁用超级管理员（id=4，超管数≥2）
{
  "id": 4,
  "status": "INACTIVE",
  "verifyPassword": "admin"
}
```

```json
// TC-8.4-101 更新超管但不传 verifyPassword（应报错）
{
  "id": 4,
  "name": "未验证更新"
}
```

```json
// TC-8.4-102 更新超管但 verifyPassword 错误（应报密码错误）
{
  "id": 4,
  "name": "密码错误测试",
  "verifyPassword": "wrongpwd"
}
```

```json
// TC-8.4-103 status 值无效（应报错）
{
  "id": 3,
  "status": "DISABLED"
}
```

```json
// TC-8.4-104 禁用最后一个活跃超级管理员（碰 countActiveSuperAdmins 保护）
{
  "id": 1,
  "status": "INACTIVE",
  "verifyPassword": "admin"
}
```

```json
// TC-8.4-201 id不存在
{
  "id": 9999,
  "name": "不存在的id"
}
```

```json
// TC-8.4-202 缺少 id 字段
{
  "name": "无id测试"
}
```

```json
// TC-8.4-901 权限测试（Authorization 覆盖为 {{adminToken}}）
{
  "id": 3,
  "name": "权限测试"
}
```

**业务规则**

1. `id` 为必填；其他字段均为可选——不传则不更新对应字段（补丁式更新）
2. **可更新字段**：`name`、`phone`、`email`、`avatar`、`status`；`username`、`isSuper`、`role`、`password` 不在更新范围内
3. 目标为超级管理员（isSuper=1）时，`verifyPassword` 必填，需提供操作者自身密码；验证失败返回错误
4. 目标为普通管理员（isSuper=0）时，无需 `verifyPassword`，传入也会被忽略（不报错）
5. **`status` 字段**：如果传入，必须为 `ACTIVE` 或 `INACTIVE`（大小写敏感），其他値返回错误
6. **最后活跃超管保护**：若 `status=INACTIVE` 且目标超管当前状态为 ACTIVE，后端检查 `countActiveSuperAdmins()`（仅统计 ACTIVE 超管）是否 ≤1；若是则拒绝禁用
7. **会话踢出**：账号被禁用后，后端即刻删除该账号对应的 Redis Token，已登录会话天然失效，下次请求将返回 401/403
8. `operatorId` 由后端从 JWT Token 自动提取，Body 中传入将被完全忽略（安全防护）

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 管理员编辑表单填写完毕，点击"保存"按钮后触发                 |
| **请求构造** | JSON body 含 `id` + 已修改字段；若目标 isSuper=1，弹出"请输入您的密码以验证身份"对话框，将密码追加为 `verifyPassword` |
| **响应处理** | 成功：`ElMessage.success("更新成功")`，关闭对话框并刷新 8.1 列表；失败：展示 `msg`，不关闭对话框 |
| **注意事项** | 操作超管目标时，前端应主动提示用户需要二次验证密码；禁用超管前建议确认当前可用超管数量；状态开关应在接口成功回调后才切换 UI |

**接口备注与改进建议**

- **已实现**：`status` 字段已并入本接口，单次调用可同时更新信息与状态；超管状态修改也需要二次验证，设计更安全
- **前后端约定**：更新成功后 `data=null`；前端需额外调用 8.2 刷新最新展示数据

---

### 8.5 删除管理员 🔐 

**功能描述**: 批量物理删除管理员账号（不可恢复），支持单条或多条。目标中包含超级管理员（isSuper=1）时，需提供操作者自身密码（`verifyPassword`）进行二次验证。系统保护：不能删除自己的账号；不能删除最后一个活跃超级管理员

**接口信息**

- **请求方法**: `DELETE`
- **请求路径**: `{{baseUrl}}/api/admin/batch`
- **Content-Type**: `application/json`
- **权限**: 🔐 SUPER_ADMIN

**请求Body参数 (JSON)**

| 参数名         | 类型      | 是否必填                   | 说明                                             |
| -------------- | --------- | -------------------------- | ------------------------------------------------ |
| ids            | Integer[] | **是**                     | 待删除的管理员 ID 数组，不能为空                 |
| verifyPassword | String    | **目标含超管时必填**       | 操作者自身密码；目标全为普通管理员时可省略此字段 |

> 🔒 **operatorId 安全说明**：操作者 id 由后端从 JWT Token 自动提取，Body 中传入 `operatorId` 将被完全忽略。

**返回数据结构**

```json
{
  "code": 200,
  "msg": "成功删除 2 个管理员",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务 500", () => pm.expect(res.code).to.equal(500));
```

**测试用例表**

| 用例编号   | 测试场景                                 | Body                                                                           | 预期结果                             |
| ---------- | ---------------------------------------- | ------------------------------------------------------------------------------ | ------------------------------------ |
| TC-8.5-001 | 批量删除普通管理员（来自TC-8.3-001）     | `{"ids":[{{newNormalAdminId}}]}`                                               | 200，删除成功；回查该ID已不存在      |
| TC-8.5-002 | 删除含超管（来自TC-8.3-002）需二次验证   | `{"ids":[{{newSuperAdminId}}],"verifyPassword":"admin"}`                       | 200，二次验证通过，删除成功          |
| TC-8.5-003 | 批量删除多条普通管理员                   | `{"ids":[{{id1}},{{id2}}]}`                                                   | 200，成功删除 2 个管理员             |
| TC-8.5-101 | ids 中包含自己（id=1）                   | `{"ids":[1]}`                                                                  | 错误，不能删除自己的账号             |
| TC-8.5-102 | 删除含超管但不传 verifyPassword          | `{"ids":[4]}`                                                                  | 错误，此操作需要输入您的密码进行验证 |
| TC-8.5-103 | 删除含超管但 verifyPassword 错误         | `{"ids":[4],"verifyPassword":"wrongpwd"}`                                      | 错误，密码错误，操作取消             |
| TC-8.5-104 | ids 为空数组                             | `{"ids":[]}`                                                                   | 错误，管理员ID列表不能为空           |
| TC-8.5-201 | id不存在                                 | `{"ids":[9999]}`                                                               | 错误，管理员不存在                   |
| TC-8.5-901 | 普通管理员（adminToken）访问             | Authorization覆盖为`{{adminToken}}`                                            | 403权限不足                          |

**各测试用例 Body**

```json
// TC-8.5-001 删除普通管理员（单条）
{
  "ids": [{{newNormalAdminId}}]
}
```

```json
// TC-8.5-002 删除超级管理员（需要 verifyPassword）
{
  "ids": [{{newSuperAdminId}}],
  "verifyPassword": "admin"
}
```

```json
// TC-8.5-003 批量删除多条
{
  "ids": [{{newNormalAdminId}}, {{newNormalAdminId2}}]
}
```

```json
// TC-8.5-101 ids包含自己（id=1，当前 superAdminToken 对应账号）
{
  "ids": [1]
}
```

```json
// TC-8.5-102 删除超管但不传 verifyPassword
{
  "ids": [4]
}
```

```json
// TC-8.5-103 删除超管但 verifyPassword 错误
{
  "ids": [4],
  "verifyPassword": "wrongpwd"
}
```

```json
// TC-8.5-104 空数组
{
  "ids": []
}
```

```json
// TC-8.5-201 id不存在
{
  "ids": [9999]
}
```

```json
// TC-8.5-901 权限测试（Authorization 覆盖为 {{adminToken}}）
{
  "ids": [5]
}
```

**业务规则**

1. `ids` 数组不能为空，至少包含一个管理员 ID
2. 不能删除自己的账号（operatorId 出现在 ids 中），返回错误
3. ids 中包含超级管理员（isSuper=1）时，`verifyPassword` 必填，验证失败中止整批操作
4. ids 中全为普通管理员（isSuper=0）时，无需 `verifyPassword`
5. **最后活跃超管保护**：如果目标为 ACTIVE 超级管理员，且 `countActiveSuperAdmins()` ≤ 1，拒绝删除
6. 删除为物理删除，不可恢复
7. `operatorId` 由后端从 JWT 自动提取，Body 中传入将被忽略（安全防护）
8. 后端通过 `adminService.batchDelete()` 在**单一事务**内逐条调用 `deleteById()`，任意一条失败即全批回滚（`@Transactional(rollbackFor = Exception.class)`）

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 管理员列表勾选多条后点击"批量删除"；或单条删除时传 `ids:[id]` |
| **请求构造** | `DELETE /api/admin/batch`，Body 含 `ids` 数组；若目标含 isSuper=1，需先弹密码输入框附 `verifyPassword` |
| **响应处理** | 成功：`ElMessage.success(msg)`，刷新列表；失败：展示 `msg`（如"密码错误，操作取消"） |
| **注意事项** | 删除不可逆，前端必须有"确认删除"二次弹窗；批量中含超管时，在确认弹窗内增加密码输入框 |

**接口备注与改进建议**

- **已实现**：物理删除；合并原 `DELETE /{id}` 为统一批量入口；`adminService.batchDelete()` 加 `@Transactional` 保证原子性，任一失败全批回滚
- **潜在改进**：改为软删除，增加 `deleted` 字段支持恢复
- **前后端约定**：`data=null`，前端通过 `msg` 和 HTTP 状态码判断成功失败

---

### 8.6 重置管理员密码 🔐 

**功能描述**: 将指定管理员密码重置为 `admin`，并向该管理员发送站内通知。目标为超级管理员（isSuper=1）时，需提供操作者自身密码（`verifyPassword`）进行二次验证。不能重置自己的密码（请使用个人中心"修改密码"功能）

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/admin/reset-password/{id}`
- **Content-Type**: `application/json`（Body 可选）
- **权限**: 🔐 SUPER_ADMIN

**请求参数**

| 位置 | 参数名         | 类型    | 是否必填             | 说明                                              |
| ---- | -------------- | ------- | -------------------- | ------------------------------------------------- |
| Path | id             | Integer | **是**               | 目标管理员 ID                                     |
| Body | verifyPassword | String  | **目标为超管时必填** | 操作者自身密码；目标为普通管理员时可省略整个 Body |

> 🔒 **operatorId 安全说明**：操作者 id 由后端从 JWT Token 自动提取，Body 中传入 `operatorId` 将被完全忽略。

**返回数据结构**

```json
{
  "code": 200,
  "msg": "密码已重置为admin",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务 500", () => pm.expect(res.code).to.equal(500));
```

**测试用例表**

| 用例编号   | 测试场景                       | URL / Body                                                   | 预期结果                              |
| ---------- | ------------------------------ | ------------------------------------------------------------ | ------------------------------------- |
| TC-8.6-001 | 重置普通管理员密码（id=3）     | PUT `/api/admin/reset-password/3`，无Body                    | 200，msg含"admin"；id=3可用新密码登录 |
| TC-8.6-002 | 重置超级管理员密码（id=4）     | PUT `/api/admin/reset-password/4`，Body: `{"verifyPassword":"admin"}` | 200，二次验证通过，密码已重置         |
| TC-8.6-101 | 重置自己的密码（id=1）         | PUT `/api/admin/reset-password/1`，无Body                    | 错误，不能重置自己的密码              |
| TC-8.6-102 | 重置超管但不传 verifyPassword  | PUT `/api/admin/reset-password/4`，无Body                    | 错误，此操作需要输入您的密码进行验证  |
| TC-8.6-103 | 重置超管但 verifyPassword 错误 | PUT `/api/admin/reset-password/4`，Body: `{"verifyPassword":"wrongpwd"}` | 错误，密码错误，操作取消              |
| TC-8.6-201 | id不存在                       | PUT `/api/admin/reset-password/9999`，无Body                 | 错误，管理员不存在                    |
| TC-8.6-901 | 普通管理员（adminToken）访问   | PUT `/api/admin/reset-password/3`（Authorization覆盖为`{{adminToken}}`） | 403权限不足                           |

**各测试用例 URL 与 Body**

```
// TC-8.6-001 重置普通管理员密码（id=3，manager01，无Body）
PUT {{baseUrl}}/api/admin/reset-password/3
```

```json
// TC-8.6-002 重置超级管理员密码（id=4，需要 verifyPassword）
// URL: PUT {{baseUrl}}/api/admin/reset-password/4
{
  "verifyPassword": "admin"
}
```

```
// TC-8.6-101 重置自己的密码（id=1，应报错）
PUT {{baseUrl}}/api/admin/reset-password/1
```

```
// TC-8.6-102 重置超管但不传 verifyPassword（无Body，应报错）
PUT {{baseUrl}}/api/admin/reset-password/4
```

```json
// TC-8.6-103 重置超管但 verifyPassword 错误
// URL: PUT {{baseUrl}}/api/admin/reset-password/4
{
  "verifyPassword": "wrongpwd"
}
```

```
// TC-8.6-201 id不存在
PUT {{baseUrl}}/api/admin/reset-password/9999
```

```
// TC-8.6-901 权限测试（Authorization 覆盖为 {{adminToken}}）
PUT {{baseUrl}}/api/admin/reset-password/3
```

**业务规则**

1. 不能重置自己的密码（targetId == operatorId），须使用个人中心"修改密码"接口
2. 重置后新密码统一为 `admin`（BCrypt 加密存储），不支持指定新密码
3. 目标为超级管理员（isSuper=1）时，`verifyPassword` 必填；目标为普通管理员时无需 Body
4. 密码重置成功后，后端尝试向目标管理员发送站内通知（通知失败不影响重置成功响应）
5. `operatorId` 由后端从 JWT 自动提取，Body 中传入将被忽略（安全防护）

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 管理员列表点击"重置密码"后，确认对话框确认；若目标 isSuper=1，需先弹密码确认框 |
| **请求构造** | 普通管理员：`PUT /api/admin/reset-password/{id}`，无 Body；超管：同 URL，附 Body `{"verifyPassword":"..."}` |
| **响应处理** | 成功：`ElMessage.success("密码已重置为 admin，请告知被重置者尽快修改")`；失败：展示 `msg` |
| **注意事项** | 重置成功后提示操作者告知被重置者及时修改密码；目标 isSuper=1 时，与删除操作相同需要密码输入框 |

**接口备注与改进建议**

- **已知限制**：重置密码固定为 `admin`；不支持指定新密码
- **潜在改进**：支持管理员指定临时密码；增加"首次登录必须修改密码"的强制标记
- **前后端约定**：`data=null`；`msg` 含 "admin" 字符串，前端可据此展示提示

---

### 8.7 查询所有管理员列表 🔐 

**功能描述**: 不分页查询全部管理员列表，适用于下拉选择器等场景。结果按 `is_super DESC, id ASC` 排序

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/admin/list`
- **权限**: 🔐 SUPER_ADMIN

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "id": 1,
      "username": "superadmin",
      "name": "超级管理员",
      "phone": "13800000000",
      "email": "superadmin@bank.com",
      "avatar": null,
      "isSuper": 1,
      "status": "ACTIVE",
      "role": "ADMIN"
    },
    {
      "id": 2,
      "username": "admin",
      "name": "系统管理员",
      "phone": "13800138000",
      "email": "562596639ly@gmail.com",
      "avatar": null,
      "isSuper": 0,
      "status": "ACTIVE",
      "role": "ADMIN"
    }
  ]
}
```

> 💡 **返回结构说明**：`data` 为 `List<Admin>` 数组（不分页）。`password` 字段由 `@JsonProperty(access = WRITE_ONLY)` 保护，不出现在响应中。

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
pm.test("data是数组", () => pm.expect(res.data).to.be.an("array"));
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务 500", () => pm.expect(res.code).to.equal(500));
```

**测试用例表**

| 用例编号   | 测试场景                     | URL                        | 预期结果                              |
| ---------- | ---------------------------- | -------------------------- | ------------------------------------- |
| TC-8.7-001 | 查询所有管理员               | `GET /api/admin/list`      | 200，data 为数组，length≥5，无password |
| TC-8.7-901 | 普通管理员（adminToken）访问 | Authorization覆盖为`{{adminToken}}` | 403权限不足                   |

**各测试用例 URL**

```
// TC-8.7-001 查询全部管理员列表
GET {{baseUrl}}/api/admin/list

// TC-8.7-901 权限测试（Authorization 覆盖为 {{adminToken}}）
GET {{baseUrl}}/api/admin/list
```

**业务规则**

1. 不接受任何查询参数，返回全量管理员列表
2. 结果按 `is_super DESC, id ASC` 排序（与分页接口一致）
3. `password` 字段由 `@JsonProperty(access = WRITE_ONLY)` 保护，不出现在响应中
4. 适用于管理员下拉选择器、快速浏览等无需分页的场景

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 需要管理员下拉列表时（如"转交给管理员"选择器）               |
| **请求构造** | 无参数，直接 `GET /api/admin/list`                           |
| **响应处理** | 成功：渲染下拉列表；失败：展示 `msg` 错误提示               |
| **注意事项** | 数据量大时建议改用 8.1 分页接口；当前管理员数量有限适合全量加载 |

---

## 九、数据库备份模块

**重要说明**

1. 备份配置底层已收敛为专用表 `database_backup_config`，不再复用通用配置表模型。
2. `lastBackupTime` 由后端备份任务自动维护，前端与测试手册只将其视为结果字段，不再单独设计“历史接口”。
3. 当前后端接口已按本章结构统一为 `status`、`settings`、`manual` 三个入口。

### 9.1 获取备份状态 🔐 

**功能描述**: 查询数据库备份的当前状态与核心配置，作为本模块唯一的“读取类主入口”接口。

**接口信息**

- **请求方法**: `GET`
- **请求路径**: `{{baseUrl}}/api/database-backup/status`
- **权限**: 🔐 SUPER_ADMIN

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "enabled": true,
    "intervalDays": 7,
    "lastBackupTime": "2024-10-20 02:00:00"
  }
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务 500", () => pm.expect(res.code).to.equal(500));
```

**测试用例表**

| 用例编号   | 测试场景         | URL                                  | 预期结果                                        |
| ---------- | ---------------- | ------------------------------------ | ----------------------------------------------- |
| TC-9.1-001 | 基础查询备份状态 | `GET /api/database-backup/status`    | 200，返回 `enabled/intervalDays/lastBackupTime` |
| TC-9.1-901 | 普通管理员访问   | Authorization覆盖为 `{{adminToken}}` | 403 权限不足                                    |

**各测试用例 URL**

```
// TC-9.1-001 基础查询
GET {{baseUrl}}/api/database-backup/status
```

```
// TC-9.1-901 权限测试（Authorization 覆盖为 {{adminToken}}）
GET {{baseUrl}}/api/database-backup/status
```

**业务规则**

1. 本接口是本模块唯一的状态查询入口。
2. `enabled`、`intervalDays`、`lastBackupTime` 必须在同一响应中返回，避免重复设计读取接口。
3. `lastBackupTime` 为空时表示系统尚未产生成功备份。

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 进入备份设置页时自动加载；手动备份或更新配置后立即刷新       |
| **请求构造** | 无参数，直接 `GET /api/database-backup/status`               |
| **响应处理** | 成功：回填开关、间隔、上次备份时间；失败：`ElMessage.error(msg)` |
| **注意事项** | `lastBackupTime` 可能为 `null`，前端需显示“尚未备份”而不是报错 |

**接口备注与改进建议**

- **已知限制**：仅返回最新备份时间，不提供历史备份列表
- **潜在改进**：可增加 `nextBackupTime` 字段，便于前端展示预计执行时间
- **前后端约定**：时间字段统一为 `yyyy-MM-dd HH:mm:ss` 字符串或 `null`

### 9.2 更新备份配置 🔐 

**功能描述**: 统一更新数据库自动备份配置，包括启用状态与备份间隔。

**接口信息**

- **请求方法**: `PUT`
- **请求路径**: `{{baseUrl}}/api/database-backup/settings`
- **Content-Type**: `application/json`
- **权限**: 🔐 SUPER_ADMIN

**请求Body参数 (raw JSON)**

| Key          | Type    | 是否必填           | Value示例 | Description          |
| ------------ | ------- | ------------------ | --------- | -------------------- |
| enabled      | Boolean | 是                 | true      | 自动备份开关         |
| intervalDays | Integer | 启用自动备份时必填 | 7         | 备份间隔天数，需 ≥ 1 |

**返回数据结构**

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": "备份配置更新成功"
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务 500", () => pm.expect(res.code).to.equal(500));
```

**测试用例表**

| 用例编号   | 测试场景                | Body                                 | 预期结果                          |
| ---------- | ----------------------- | ------------------------------------ | --------------------------------- |
| TC-9.2-001 | 启用自动备份（7天）     | `{"enabled":true,"intervalDays":7}`  | 200，更新成功                     |
| TC-9.2-002 | 禁用自动备份            | `{"enabled":false}`                  | 200，更新成功                     |
| TC-9.2-003 | 启用自动备份（1天边界） | `{"enabled":true,"intervalDays":1}`  | 200，更新成功                     |
| TC-9.2-201 | 启用但缺少间隔          | `{"enabled":true}`                   | HTTP 200，业务码500，提示间隔非法 |
| TC-9.2-202 | 启用且间隔为0           | `{"enabled":true,"intervalDays":0}`  | HTTP 200，业务码500，提示间隔非法 |
| TC-9.2-203 | 启用且间隔为负数        | `{"enabled":true,"intervalDays":-1}` | HTTP 200，业务码500，提示间隔非法 |
| TC-9.2-901 | 普通管理员访问          | Authorization覆盖为 `{{adminToken}}` | 403 权限不足                      |

**各测试用例 Body**

```json
// TC-9.2-001 启用自动备份，间隔7天
{
  "enabled": true,
  "intervalDays": 7
}
```

```json
// TC-9.2-002 禁用自动备份
{
  "enabled": false
}
```

```json
// TC-9.2-003 启用自动备份，间隔1天（边界）
{
  "enabled": true,
  "intervalDays": 1
}
```

```json
// TC-9.2-201 启用但缺少间隔（业务码500，应报错）
{
  "enabled": true
}
```

```json
// TC-9.2-202 启用且间隔为0（业务码500，应报错）
{
  "enabled": true,
  "intervalDays": 0
}
```

```json
// TC-9.2-203 启用且间隔为负数（业务码500，应报错）
{
  "enabled": true,
  "intervalDays": -1
}
```

```json
// TC-9.2-901 权限测试（Authorization 覆盖为 {{adminToken}}）
{
  "enabled": true,
  "intervalDays": 7
}
```

**业务规则**

1. 本接口是本模块唯一的配置更新入口。
2. 原“更新备份配置”与“切换备份开关”功能合并到本接口。
3. `enabled=false` 时允许不传 `intervalDays`。
4. `enabled=true` 时，`intervalDays` 必须是大于等于 1 的整数。
5. 本接口只更新备份配置，不直接触发备份执行。

**前端集成说明**

| 场景         | 说明                                                         |
| ------------ | ------------------------------------------------------------ |
| **调用时机** | 用户在备份设置页点击“保存配置”按钮时触发                     |
| **请求构造** | 开关为开启时必须提交 `intervalDays`；关闭时仅提交 `enabled=false` |
| **响应处理** | 成功：`ElMessage.success` 并刷新 9.1；失败：展示后端 `msg`   |
| **注意事项** | 前端应在提交前做一次 `intervalDays >= 1` 本地校验，减少无效请求 |

**接口备注与改进建议**

- **已知限制**：当前仅支持“按天”间隔，不支持按小时/周/月
- **潜在改进**：可扩展 `intervalUnit`（DAY/WEEK）并提供 cron 高级模式
- **前后端约定**：`enabled=false` 时 `intervalDays` 允许缺省，不应前端强制传 0

---

### 9.3 手动触发数据库备份 🔐 

**功能描述**: 超级管理员手动触发一次数据库备份，无需等待定时任务。

**接口信息**

- **请求方法**: `POST`
- **请求路径**: `{{baseUrl}}/api/database-backup/manual`
- **权限**: 🔐 SUPER_ADMIN

**返回数据结构**

```json
{
  "code": 200,
  "msg": "数据库备份成功",
  "data": null
}
```

**Tests 脚本**

```javascript
// 正向测试
var res = pm.response.json();
pm.test("HTTP 200", () => pm.expect(pm.response.code).to.equal(200));
pm.test("业务 200", () => pm.expect(res.code).to.equal(200));
```

```javascript
// 错误用例测试
var res = pm.response.json();
pm.test("HTTP状态码200", function () { pm.expect(pm.response.code).to.equal(200); });
pm.test("业务状态码非200", function () { pm.expect(res.code).to.not.equal(200); });
```

```javascript
// 权限测试（Authorization 覆盖为 {{adminToken}}）
var res = pm.response.json();
pm.test("HTTP 403", () => pm.expect(pm.response.code).to.equal(403));
pm.test("业务 500", () => pm.expect(res.code).to.equal(500));
```

**测试用例表**

| 用例编号   | 测试场景         | URL                                  | 预期结果                  |
| ---------- | ---------------- | ------------------------------------ | ------------------------- |
| TC-9.3-001 | 超管手动触发备份 | `POST /api/database-backup/manual`   | 200，返回“数据库备份成功” |
| TC-9.3-901 | 普通管理员访问   | Authorization覆盖为 `{{adminToken}}` | 403 权限不足              |

**各测试用例 URL**

```
// TC-9.3-001 手动备份
POST {{baseUrl}}/api/database-backup/manual
```

```
// TC-9.3-901 权限测试（Authorization 覆盖为 {{adminToken}}）
POST {{baseUrl}}/api/database-backup/manual
```

**业务规则**

1. 手动备份不受自动备份开关影响。
2. 备份成功后必须自动更新 `lastBackupTime`。
3. 备份文件名建议格式：`backup_YYYYMMDD_HHmmss.sql`。
4. 本接口是本模块唯一的执行类接口。

**前端集成说明**

| 场景         | 说明                                                   |
| ------------ | ------------------------------------------------------ |
| **调用时机** | 用户点击“立即备份”按钮后触发                           |
| **请求构造** | 无参数，直接 `POST /api/database-backup/manual`        |
| **响应处理** | 成功：提示成功并刷新 9.1；失败：提示失败并建议查看日志 |
| **注意事项** | 建议按钮加 loading 与防重复点击，避免短时间多次触发    |

**接口备注与改进建议**

- **已知限制**：当前返回仅有执行结果，不返回备份文件路径/大小
- **潜在改进**：可返回 `backupFileName`、`backupSize`、`durationMs` 便于审计
- **前后端约定**：前端以 `code` 与 `msg` 判定结果，失败信息原样展示

**使用场景**

- 系统升级前备份
- 大批量数据操作前备份
- 定期手工校验备份链路
- 重要测试场景前创建恢复点

### 备份文件说明

**备份文件命名规则**

```
backup_20241026_143000.sql
格式：backup_YYYYMMDD_HHmmss.sql
```

**备份文件内容**

- 完整的数据库结构（CREATE TABLE语句）
- 所有表的数据（INSERT语句）
- 可直接用于MySQL导入恢复

**备份文件位置**

- 通常保存在服务器配置的备份目录
- 具体路径以后端配置为准
- 建议定期将备份文件转移到独立存储介质

## 📊 模块总览

| 序号     | 模块名称                 | 接口数量     | 核心功能                     |
| -------- | ------------------------ | ------------ | ---------------------------- |
| 1        | 登录认证模块             | 5            | 登录、短信验证码、重置密码、获取/更新个人信息 |
| 2        | 员工管理模块             | 10           | 员工CRUD、状态管理、统计     |
| 3        | 课程管理模块             | 14           | 课程管理、选课、评分、统计   |
| 4        | 请假申请模块             | 11           | 请假申请、审批、统计         |
| 5        | 缺勤记录模块             | 9            | 缺勤记录、月度统计、排名     |
| 6        | 通知管理模块             | 15           | 通知发送、已读、删除、未读数 |
| 7        | 培训文件模块             | 10           | 文件上传、下载、热门文件     |
| 8        | 管理员管理模块           | 11           | 管理员CRUD、二次验证         |
| 9        | 数据库备份与备份配置模块 | 3            | 备份配置、状态查询、手动备份 |
| **合计** | **9个模块**              | **88个接口** | **收敛后的银行培训系统API**  |

## 常见HTTP状态码

| 状态码 | 说明       | 常见原因        |
| ------ | ---------- | --------------- |
| 200    | 成功       | 请求处理成功    |
| 401    | 未授权     | token无效或过期 |
| 403    | 禁止访问   | 权限不足        |
| 404    | 未找到     | 接口路径错误    |
| 500    | 服务器错误 | 业务逻辑错误    |

## **后续工作**

- ✅ 接口文档编写完成
- ⏳ Postman Collection导出
- ⏳ 自动化测试脚本编写
- ⏳ 接口性能测试
