# 银行员工培训管理系统

**基于 Spring Boot + Vue 3 的银行员工培训管理系统** | 本科毕业设计

[![Java](https://img.shields.io/badge/Java-8-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.5.9-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3.x-42b883.svg)](https://vuejs.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-blue.svg)](https://www.mysql.com/)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

---

> **English version below** | [Jump to English](#bank-employee-training-management-system)

---

## 项目简介

本系统针对中小银行员工培训管理场景中普遍存在的痛点——通知依赖即时通讯工具、报名数据分散、考核记录缺乏统一归口——设计并实现了一套前后端分离的培训管理平台。后端基于 Spring Boot 构建 RESTful API 服务，Spring Security 与 JWT 负责认证鉴权，MyBatis 完成对象关系映射，Redis 缓存登录令牌；前端采用 Vue 3 与 Element Plus 构建单页应用，Axios 处理异步数据交互。系统划分三种用户角色，覆盖课程管理、员工选课、请假审批、缺勤记录、培训资料共享及站内通知等核心业务，将原本散落于各渠道的培训事务统一纳入平台管理，有效提升了培训流程的规范化程度。

---

### 用户角色

| 角色 | 功能模块设计 |
|------|------|
| **超级管理员 (SUPER_ADMIN)** | 拥有管理员全部功能，外加管理员管理和数据库备份 |
| **管理员 (ADMIN)** | 员工管理、课程管理、选课管理、请假审批、缺勤记录、通知管理、培训资料、个人信息 |
| **员工 (EMPLOYEE)** | 课程中心、我的课程、请假申请、我的考勤、通知中心、培训资料、个人信息 |

---

### 核心功能

| 功能模块 | 说明 |
|----------|------|
| **用户登录与安全认证** | 三种角色统一登录入口，Spring Security + JWT 认证，Token 缓存于 Redis（24 小时有效），支持滑动续期与服务端主动失效 |
| **员工管理** | 管理员对员工信息进行增删改查，支持多条件组合搜索与分页展示，提供批量删除（含事务回滚）、密码重置及多维度数据统计 |
| **课程管理与选课** | 管理员创建、编辑、删除课程，管理选课记录及成绩录入；员工在线选退课，系统自动校验课程状态、容量和重复报名，选课成功后触发通知 |
| **请假审批** | 员工提交请假申请，系统校验日期合法性与冲突；管理员审批（通过/驳回），驳回须填写原因；审批结果自动通知员工 |
| **通知管理** | 支持发送给全员、全体员工、全体管理员或指定用户；双表架构独立追踪每位用户的已读状态；支持未读数量实时提示 |
| **培训资料管理** | 管理员上传培训文件（PDF、Office、图片、视频等），按分类组织；员工在线检索与下载，系统自动记录下载次数 |
| **缺勤记录管理** | 管理员录入员工缺勤（迟到、早退、旷工等），校验重复录入；录入后自动通知员工 |
| **数据库备份管理** | 超级管理员专属功能，支持手动触发与自动定时备份（可配置间隔天数），调用 mysqldump 生成备份文件 |
| **管理员管理** | 超级管理员管理普通管理员账号，对超级管理员账号的操作需二次密码验证 |
| **个人信息管理** | 所有用户可修改姓名、手机号、邮箱，支持密码修改（强度校验：8~16 位，含数字、大小写字母、特殊字符两种以上） |
| **忘记密码** | 通过短信验证码（阿里云 SMS）完成自助密码重置，无需管理员介入；开发环境未配置 SMS 时自动降级至控制台打印验证码 |

---

## 技术栈

### 后端

| 技术 | 版本 | 说明 |
|------|------|------|
| Spring Boot | 2.5.9 | 主框架，简化配置，构建 RESTful API |
| Spring Security | 5.5.x | 认证与接口权限控制 |
| MyBatis | 2.2.1 | ORM 框架，XML 配置灵活映射 SQL |
| MySQL | 8.0 | 关系型数据库，负责业务数据持久化 |
| Redis | 5.0+ | 缓存 JWT Token，支持快速鉴权与令牌失效 |
| Auth0 JWT | 4.4.0 | JWT 令牌生成与验证（HMAC256） |
| PageHelper | — | MyBatis 分页插件 |
| Hutool | 5.8.11 | Java 工具库 |
| 阿里云 SMS | — | 短信验证码服务（忘记密码流程） |
| QQ Mail (SMTP) | — | 邮件通知服务 |

### 前端

| 技术 | 版本 | 说明 |
|------|------|------|
| Vue | 3.x | 响应式前端框架，组件化开发 |
| Vite | — | 前端构建工具，开发服务器热更新 |
| Element Plus | 2.x | UI 组件库，提供统一视觉规范 |
| Axios | — | HTTP 请求库，含请求/响应拦截器 |
| Vue Router | 4.x | 前端路由，含角色权限守卫 |

---

## 快速开始

### 环境要求

| 工具 | 版本要求 |
|------|----------|
| Java | 8+ |
| Maven | 3.6+ |
| Node.js | 16+ |
| MySQL | 8.0 |
| Redis | 5.0+ |

### 1. 克隆仓库

```bash
git clone https://github.com/your-username/bank-training-system.git
cd bank-training-system
```

> 或者直接把代码下载到本地使用

### 2. 初始化数据库

```bash
# 创建数据库并导入初始数据（包含默认账号与 BCrypt 加密密码）
mysql -u root -p < MySQL/init_database_complete.sql
```

> 或者粘贴init_database_complete.sql代码到数据库管理工具如DataGrip、Navicat的控制台运行。

### 3. 配置后端

```bash
cd springboot/src/main/resources

# 复制配置模板
cp application-example.yml application.yml
```

编辑 `application.yml`，填写以下关键配置：

```yaml
spring:
  datasource:
    username: YOUR_DB_USERNAME   # 数据库用户名
    password: YOUR_DB_PASSWORD   # 数据库密码

  mail:
    username: YOUR_QQ_EMAIL          # QQ 邮箱
    password: YOUR_QQ_AUTH_CODE      # QQ 邮箱授权码

aliyun:
  sms:
    enabled: false               # 本地开发可设为 false
    access-key-id: YOUR_KEY_ID
    access-key-secret: YOUR_KEY_SECRET

jwt:
  secret: YOUR_STRONG_SECRET_KEY  # JWT 密钥（建议32位以上随机字符串）
```

### 4. 运行后端

```bash
cd springboot
mvn spring-boot:run
# 服务启动于 http://localhost:8888
```

### 5. 运行前端

```bash
cd vue
npm install
npm run dev
# 前端启动于 http://localhost:9999
```

### 6. 默认账号

系统初始化后包含以下测试账号：

| 工号 | 密码 | 角色 | 说明 |
|------|------|------|------|
| `superadmin` | `admin123456` | 超级管理员 | 最高权限入口 |
| `admin` | `admin123456` | 管理员 | 普通管理员 |
| `E001` | `employee123456` | 员工 | 测试员工账号 |

---

## 项目结构

```
bank-training-system/
├── springboot/                 # 后端 Spring Boot 项目
│   └── src/main/
│       ├── java/com/example/
│       │   ├── controller/     # REST API 控制器
│       │   ├── service/        # 业务逻辑层
│       │   ├── mapper/         # MyBatis 数据访问层
│       │   ├── entity/         # 数据实体类
│       │   ├── config/         # Spring Security、Redis 等配置
│       │   ├── filter/         # JWT 认证过滤器
│       │   └── task/           # 定时任务（自动下架课程、数据库备份）
│       └── resources/
│           ├── application-example.yml  # 配置模板（复制为 application.yml 使用）
│           └── mapper/         # MyBatis XML 映射文件
├── vue/                        # 前端 Vue 3 项目
│   └── src/
│       ├── web/                # 页面组件
│       ├── api/                # API 请求封装
│       ├── router/             # 路由配置（含角色权限控制）
│       └── utils/              # 工具函数（Axios 实例等）
├── MySQL/
│   └── init_database_complete.sql   # 数据库初始化脚本
└── project documentation/                   # 项目文档
```

---

## API 说明

- 所有接口以 `/api/` 为前缀
- 认证接口（`/api/auth/`）无需登录
- 其余接口需在请求头携带 JWT Token：`Authorization: Bearer <token>`
- 统一响应格式：`{ "code": 200, "msg": "success", "data": ... }`

## 页面展示

### 公共模块

**登陆界面**

![](project%20documentation/images/1.png)

**重置密码**

![](project%20documentation/images/2.png)

**个人信息**

![](project%20documentation/images/3.png)

### 员工端

**课程中心**

![](project%20documentation/images/4.png)

**我的课程**

![](project%20documentation/images/5.png)

**我的请假**

![](project%20documentation/images/6.png)

**我的考勤**

![](project%20documentation/images/7.png)

**通知中心**

![](project%20documentation/images/8.png)

**培训资料**

![](project%20documentation/images/9.png)

### 管理员端

**员工管理**

![](project%20documentation/images/10.png)

**课程管理**

![](project%20documentation/images/11.png)

**选课管理**

![](project%20documentation/images/12.png)

**请假审批**

![](project%20documentation/images/13.png)

**缺勤管理**

![](project%20documentation/images/14.png)

**通知中心**

![](project%20documentation/images/15.png)

**培训资料**

![](project%20documentation/images/16.png)

### 超级管理员端

**管理员管理**

![](project%20documentation/images/17.png)

**数据库备份**

![](project%20documentation/images/18.png)

## 备注

未防止本毕设被滥用，毕设文档并未上传，如有想要交流学习或需要毕设文档进行参考的同学，可以邮箱联系：562596639ly@gmail.com，我会提供相关文档。

---

# Bank Employee Training Management System

**A Bank Employee Training Management System based on Spring Boot + Vue 3** | Undergraduate Graduation Project

## Introduction

This system addresses common pain points in employee training management at small-to-medium banks — notifications scattered across instant messaging apps, enrollment data fragmented across spreadsheets, and no centralized record of assessments. It implements a front-end/back-end separated training management platform. The backend is built on Spring Boot with Spring Security and JWT for authentication, MyBatis for ORM, and Redis for token caching. The frontend uses Vue 3 with Element Plus, and Axios for async data communication. Three user roles cover the full training workflow: course management, employee enrollment, leave approval, absence tracking, training file sharing, and in-system notifications — consolidating training administration that was previously fragmented across multiple channels, and significantly improving process standardization.

---

### User Roles

| Role | Features |
|------|----------|
| **Super Admin (SUPER_ADMIN)** | All Admin features, plus Admin Management and Database Backup |
| **Admin (ADMIN)** | Employee Management, Course Management, Enrollment Management, Leave Approval, Absence Records, Notification Management, Training Files, Profile |
| **Employee (EMPLOYEE)** | Course Center, My Courses, Leave Requests, My Attendance, Notification Center, Training Files, Profile |

---

### Key Features

| Module | Description |
|--------|-------------|
| **Login & Authentication** | Unified login for all roles; Spring Security + JWT with Redis-cached tokens (24 h TTL), sliding expiry, and server-side invalidation |
| **Employee Management** | Full CRUD for employee records with multi-condition search, pagination, batch delete (transactional), password reset, and multi-dimension statistics |
| **Course Management & Enrollment** | Admins create and manage courses and enrollment records; employees enroll/drop online with automated checks for course status, capacity, and duplicate enrollment |
| **Leave Approval** | Employees submit leave requests; system validates dates and conflicts; admins approve or reject (rejection reason required); results auto-notified |
| **Notification Management** | Send to all users, all employees, all admins, or specific individuals; dual-table design tracks read status per user independently; real-time unread badge |
| **Training File Management** | Upload training materials (PDF, Office, images, video, etc.), organize by category; all users can search and download; download count tracked automatically |
| **Absence Record Management** | Admins log absences (late, early leave, absent, other) with duplicate-entry prevention; multi-dimension charts by month, type, and department; auto-notify employee |
| **Database Backup** | Super admin exclusive: manual trigger and scheduled auto-backup (configurable interval) via mysqldump |
| **Admin Management** | Super admin manages admin accounts; operations on other super admins require secondary password verification |
| **Profile Management** | All users can update name, phone, email, and avatar; password change enforces strength policy (8–16 chars, two character types required) |
| **Forgot Password** | Self-service password reset via SMS verification code (Alibaba Cloud SMS); falls back to console output in development when SMS is not configured |

---

## Tech Stack

### Backend

| Technology | Version | Notes |
|------------|---------|-------|
| Spring Boot | 2.5.9 | Core framework, RESTful API |
| Spring Security | 5.5.x | Authentication and role-based access control |
| MyBatis | 2.2.1 | ORM, XML-based SQL mapping |
| MySQL | 8.0 | Relational database |
| Redis | 5.0+ | JWT token cache, fast authorization |
| Auth0 JWT | 4.4.0 | Token generation and validation (HMAC256) |
| PageHelper | — | MyBatis pagination plugin |
| Hutool | 5.8.11 | Java utility library |
| Alibaba Cloud SMS | — | SMS verification code service |
| QQ Mail (SMTP) | — | Email notification service |

### Frontend

| Technology | Version | Notes |
|------------|---------|-------|
| Vue | 3.x | Reactive component-based framework |
| Vite | — | Build tool with hot module replacement |
| Element Plus | 2.x | UI component library |
| Axios | — | HTTP client with request/response interceptors |
| Vue Router | 4.x | Client-side routing with role-based guards |

---

## Quick Start

### Prerequisites

| Tool | Version |
|------|---------|
| Java | 8+ |
| Maven | 3.6+ |
| Node.js | 16+ |
| MySQL | 8.0 |
| Redis | 5.0+ |

### 1. Clone the repository

```bash
git clone https://github.com/your-username/bank-training-system.git
cd bank-training-system
```

> Or download the code directly and use it locally

### 2. Initialize the database

```bash
# Creates the database and imports seed data (including BCrypt-hashed passwords)
mysql -u root -p < MySQL/init_database_complete.sql
```

> Alternatively, paste the contents of `init_database_complete.sql` into a database management tool such as DataGrip or Navicat and run it from the console.

### 3. Configure the backend

```bash
cd springboot/src/main/resources

# Copy the configuration template
cp application-example.yml application.yml
```

Edit `application.yml` and fill in the following key configurations:

```yaml
spring:
  datasource:
    username: YOUR_DB_USERNAME   # Database username
    password: YOUR_DB_PASSWORD   # Database password

  mail:
    username: YOUR_QQ_EMAIL          # QQ email address
    password: YOUR_QQ_AUTH_CODE      # QQ email authorization code

aliyun:
  sms:
    enabled: false               # Set to false for local development
    access-key-id: YOUR_KEY_ID
    access-key-secret: YOUR_KEY_SECRET

jwt:
  secret: YOUR_STRONG_SECRET_KEY  # JWT secret key (32+ random characters recommended)
```

### 4. Run the backend

```bash
cd springboot
mvn spring-boot:run
# Backend runs on http://localhost:8888
```

### 5. Run the frontend

```bash
cd vue
npm install
npm run dev
# Frontend runs on http://localhost:9999
```

### 6. Default accounts

| Username | Password | Role | Notes |
|----------|----------|------|-------|
| `superadmin` | `admin123456` | Super Admin | Highest privilege |
| `admin` | `admin123456` | Admin | Regular admin |
| `E001` | `employee123456` | Employee | Test employee |

---

## Project Structure

```
bank-training-system/
├── springboot/                 # Spring Boot backend
│   └── src/main/
│       ├── java/com/example/
│       │   ├── controller/     # REST API controllers
│       │   ├── service/        # Business logic
│       │   ├── mapper/         # MyBatis data access
│       │   ├── entity/         # Data entities
│       │   ├── config/         # Security, Redis configs
│       │   ├── filter/         # JWT authentication filter
│       │   └── task/           # Scheduled tasks
│       └── resources/
│           ├── application-example.yml  # Config template
│           └── mapper/         # MyBatis XML mappers
├── vue/                        # Vue 3 frontend
│   └── src/
│       ├── web/                # Page components
│       ├── api/                # API modules
│       ├── router/             # Route configuration with role guards
│       └── utils/              # Utilities (Axios instance)
├── MySQL/                  # Database initialization scripts
└── project documentation/                   # Thesis and presentation materials
```

---

## API Notes

- All endpoints are prefixed with `/api/`
- Auth endpoints (`/api/auth/`) are public and require no login
- All other endpoints require a JWT token in the request header: `Authorization: Bearer <token>`
- Unified response format: `{ "code": 200, "msg": "success", "data": ... }`

## Screenshots

### Common Modules

**Login**

![](project%20documentation/images/1.png)

**Reset Password**

![](project%20documentation/images/2.png)

**Profile**

![](project%20documentation/images/3.png)

### Employee View

**Course Center**

![](project%20documentation/images/4.png)

**My Courses**

![](project%20documentation/images/5.png)

**Leave Requests**

![](project%20documentation/images/6.png)

**My Attendance**

![](project%20documentation/images/7.png)

**Notification Center**

![](project%20documentation/images/8.png)

**Training Files**

![](project%20documentation/images/9.png)

### Admin View

**Employee Management**

![](project%20documentation/images/10.png)

**Course Management**

![](project%20documentation/images/11.png)

**Enrollment Management**

![](project%20documentation/images/12.png)

**Leave Approval**

![](project%20documentation/images/13.png)

**Absence Records**

![](project%20documentation/images/14.png)

**Notification Center**

![](project%20documentation/images/15.png)

**Training Files**

![](project%20documentation/images/16.png)

### Super Admin View

**Admin Management**

![](project%20documentation/images/17.png)

**Database Backup**

![](project%20documentation/images/18.png)

---

## Notes

To prevent misuse of this graduation project, the project documentation has not been uploaded. Students who wish to discuss, learn, or reference the documentation are welcome to reach out by email: 562596639ly@gmail.com — I will provide the relevant materials.

---

## License

This project is licensed under the [MIT License](LICENSE).
