-- ============================================================================
-- 银行员工培训管理系统 - 完整数据库初始化脚本
-- Bank Employee Training Management System - Complete Database Initialization
-- ============================================================================
-- 版本: v1.0
-- 日期: 2026-4-16
-- 说明: 此脚本包含数据库创建、表结构、初始数据和测试数据
-- 使用方法: mysql -u root -p < init_database_complete.sql
-- ============================================================================

-- 删除旧数据库并创建新数据库
DROP DATABASE IF EXISTS bank_training_system;
CREATE DATABASE bank_training_system CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE bank_training_system;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ============================================
-- 第一部分: 创建数据库表结构
-- ============================================

-- ============================================
-- 1. 管理员表 (admin)
-- ============================================
DROP TABLE IF EXISTS `admin`;
CREATE TABLE `admin` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` VARCHAR(50) NOT NULL COMMENT '工号',
  `password` VARCHAR(255) NOT NULL COMMENT '密码',
  `name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `phone` VARCHAR(20) COMMENT '手机号',
  `email` VARCHAR(100) COMMENT '邮箱',
  `avatar` VARCHAR(255) COMMENT '头像',
  `role` VARCHAR(20) NOT NULL DEFAULT 'ADMIN' COMMENT '角色：ADMIN',
  `is_super` TINYINT(1) DEFAULT 0 COMMENT '是否超级管理员：0-否/1-是',
  `status` VARCHAR(20) DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/INACTIVE',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='管理员表';

-- ============================================
-- 2. 员工表 (employee)
-- ============================================
DROP TABLE IF EXISTS `employee`;
CREATE TABLE `employee` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` VARCHAR(50) NOT NULL COMMENT '工号',
  `password` VARCHAR(255) NOT NULL COMMENT '密码',
  `name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `phone` VARCHAR(20) COMMENT '手机号',
  `email` VARCHAR(100) COMMENT '邮箱',
  `sex` VARCHAR(10) COMMENT '性别：男/女',
  `birth` VARCHAR(20) COMMENT '出生日期',
  `avatar` VARCHAR(255) COMMENT '头像',
  `department` VARCHAR(100) COMMENT '部门',
  `position` VARCHAR(100) COMMENT '职位',
  `hire_date` VARCHAR(20) COMMENT '入职日期',
  `role` VARCHAR(20) NOT NULL DEFAULT 'EMPLOYEE' COMMENT '角色：EMPLOYEE',
  `status` VARCHAR(20) DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/INACTIVE',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='员工表';

-- ============================================
-- 3. 培训课程表 (course)
-- ============================================
DROP TABLE IF EXISTS `course`;
CREATE TABLE `course` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name` VARCHAR(100) NOT NULL COMMENT '课程名称',
  `no` VARCHAR(50) NOT NULL COMMENT '课程编号',
  `description` TEXT COMMENT '课程描述',
  `times` VARCHAR(50) COMMENT '课时',
  `teacher` VARCHAR(50) COMMENT '授课讲师',
  `location` VARCHAR(100) COMMENT '培训地点',
  `start_date` VARCHAR(20) COMMENT '开始日期',
  `end_date` VARCHAR(20) COMMENT '结束日期',
  `capacity` INT COMMENT '容量（最多人数）',
  `enrolled` INT DEFAULT 0 COMMENT '已报名人数',
  `status` VARCHAR(20) DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/INACTIVE',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_course_no` (`no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='培训课程表';

-- ============================================
-- 4. 员工选课记录表 (employee_course)
-- ============================================
DROP TABLE IF EXISTS `employee_course`;
CREATE TABLE `employee_course` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `employee_id` INT NOT NULL COMMENT '员工ID',
  `course_id` INT NOT NULL COMMENT '课程ID',
  `enroll_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '选课时间',
  `status` VARCHAR(20) DEFAULT 'ENROLLED' COMMENT '状态：ENROLLED/COMPLETED/DROPPED',
  `score` DECIMAL(5,2) COMMENT '成绩',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_employee_id` (`employee_id`),
  KEY `idx_course_id` (`course_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='员工选课记录表';

-- ============================================
-- 5. 请假申请表 (leave_request)
-- ============================================
DROP TABLE IF EXISTS `leave_request`;
CREATE TABLE `leave_request` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `employee_id` INT NOT NULL COMMENT '员工ID',
  `leave_type` VARCHAR(50) NOT NULL COMMENT '请假类型：病假/事假/年假/其他',
  `start_date` VARCHAR(20) NOT NULL COMMENT '开始日期',
  `end_date` VARCHAR(20) NOT NULL COMMENT '结束日期',
  `days` DECIMAL(5,1) COMMENT '请假天数',
  `reason` TEXT COMMENT '请假原因',
  `status` VARCHAR(20) DEFAULT 'PENDING' COMMENT '状态：PENDING/APPROVED/REJECTED',
  `approver_id` INT COMMENT '审批人ID',
  `approve_time` DATETIME COMMENT '审批时间',
  `approve_comment` TEXT COMMENT '审批意见',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_employee_id` (`employee_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='请假申请表';

-- ============================================
-- 6. 缺勤记录表 (absence_record)
-- ============================================
DROP TABLE IF EXISTS `absence_record`;
CREATE TABLE `absence_record` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `employee_id` INT NOT NULL COMMENT '员工ID',
  `absence_date` VARCHAR(20) NOT NULL COMMENT '缺勤日期',
  `absence_type` VARCHAR(50) NOT NULL COMMENT '缺勤类型：迟到/早退/旷工/请假',
  `reason` TEXT COMMENT '缺勤原因',
  `remark` VARCHAR(255) COMMENT '备注',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_employee_id` (`employee_id`),
  KEY `idx_absence_date` (`absence_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='缺勤记录表';

-- ============================================
-- 7. 通知表 (notification)
-- ============================================
DROP TABLE IF EXISTS `notification`;
CREATE TABLE `notification` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `title` VARCHAR(200) NOT NULL COMMENT '通知标题',
  `content` TEXT NOT NULL COMMENT '通知内容',
  `type` VARCHAR(50) COMMENT '通知类型：系统通知/培训通知/公告',
  `sender_id` INT COMMENT '发送者ID',
  `target_type` VARCHAR(20) DEFAULT 'ALL' COMMENT '目标类型：ALL/EMPLOYEE/ADMIN/PERSONAL',
  `target_id` INT COMMENT '目标ID（如果是个人）',
  `target_role` VARCHAR(20) COMMENT '目标角色（PERSONAL类型时使用）：EMPLOYEE/ADMIN',
  `priority` VARCHAR(20) DEFAULT 'NORMAL' COMMENT '优先级：HIGH/NORMAL/LOW',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_target_type` (`target_type`),
  KEY `idx_target_id` (`target_id`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知表';

-- ============================================
-- 8. 通知已读记录表 (notification_read) — 每用户独立已读状态
-- ============================================
DROP TABLE IF EXISTS `notification_read`;
CREATE TABLE `notification_read` (
  `notification_id` INT NOT NULL COMMENT '通知ID',
  `user_id` INT NOT NULL COMMENT '用户ID（员工ID或管理员ID）',
  `role` VARCHAR(20) NOT NULL COMMENT '用户角色：EMPLOYEE/ADMIN',
  `is_read` TINYINT NOT NULL DEFAULT 0 COMMENT '已读状态：0-未读，1-已读',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  PRIMARY KEY (`notification_id`, `user_id`, `role`),
  KEY `idx_user_role` (`user_id`, `role`),
  CONSTRAINT `fk_nr_notification` FOREIGN KEY (`notification_id`) REFERENCES `notification` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知收件记录表（每用户一条，控制已读与删除）';

-- ============================================
-- 9. 文件管理表 (training_file)
-- ============================================
DROP TABLE IF EXISTS `training_file`;
CREATE TABLE `training_file` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `title` VARCHAR(200) NOT NULL COMMENT '文件标题',
  `file_name` VARCHAR(255) COMMENT '文件名称',
  `file_path` VARCHAR(500) COMMENT '文件路径',
  `file_type` VARCHAR(50) COMMENT '文件类型：PDF/WORD/EXCEL/PPT',
  `file_size` BIGINT COMMENT '文件大小（字节）',
  `category_id` INT DEFAULT NULL COMMENT '文件分类ID（关联training_category表）',
  `description` TEXT COMMENT '文件描述',
  `uploader_id` INT COMMENT '上传者ID',
  `download_count` INT DEFAULT 0 COMMENT '下载次数',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_category_id` (`category_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='培训文件表';

-- ============================================
-- 10. 文件类别表 (training_category)
-- ============================================
DROP TABLE IF EXISTS `training_category`;
CREATE TABLE `training_category` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name` VARCHAR(50) NOT NULL COMMENT '类别名称',
  `description` VARCHAR(200) COMMENT '类别描述',
  `sort_order` INT DEFAULT 0 COMMENT '排序权重（越小越靠前）',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='培训文件类别表';

-- ============================================
-- 11. 数据库备份配置表 (database_backup_config)
-- ============================================
DROP TABLE IF EXISTS `database_backup_config`;
CREATE TABLE `database_backup_config` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用自动备份：0-关闭/1-开启',
  `interval_days` INT NOT NULL DEFAULT 7 COMMENT '备份间隔天数',
  `last_backup_time` DATETIME DEFAULT NULL COMMENT '上次备份时间',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数据库备份配置表';

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================
-- 第二部分: 插入初始数据 (BCrypt加密密码)
-- ============================================

-- ============================================
-- 1. 管理员数据 (密码已使用BCrypt加密)
-- ============================================
-- 注意: 所有管理员密码都是 "admin123456" (BCrypt加密)
-- id 已显式指定，确保测试用例中引用的种子 id（1~6）与实际数据一致
INSERT INTO `admin` (`id`, `username`, `password`, `name`, `phone`, `email`, `role`, `is_super`, `status`) VALUES
(1, 'superadmin', '$2a$10$zWvoBGCc0qyD0u277NplHeYapfWS2PUMOKUpGLU0vWu.9Hz0dHdHi', '超级管理员', '13800000000', 'superadmin@bank.com', 'ADMIN', 1, 'ACTIVE'),
(2, 'admin', '$2a$10$zWvoBGCc0qyD0u277NplHeYapfWS2PUMOKUpGLU0vWu.9Hz0dHdHi', '系统管理员', '13800138000', '562596639ly@gmail.com', 'ADMIN', 0, 'ACTIVE'),
(3, 'manager01', '$2a$10$zWvoBGCc0qyD0u277NplHeYapfWS2PUMOKUpGLU0vWu.9Hz0dHdHi', '张经理', '13800138001', 'zhang@bank.com', 'ADMIN', 0, 'ACTIVE'),
-- INACTIVE状态的管理员（id=4,5 用于测试禁用功能；id=4 同时用于超管操作二次验证测试）
(4, 'superadmin_inactive', '$2a$10$zWvoBGCc0qyD0u277NplHeYapfWS2PUMOKUpGLU0vWu.9Hz0dHdHi', '已禁用的超级管理员', '13800000099', 'superadmin_inactive@bank.com', 'ADMIN', 1, 'INACTIVE'),
(5, 'admin_inactive', '$2a$10$zWvoBGCc0qyD0u277NplHeYapfWS2PUMOKUpGLU0vWu.9Hz0dHdHi', '已禁用的管理员', '13800138099', 'admin_inactive@bank.com', 'ADMIN', 0, 'INACTIVE'),
-- id=6: 备用超级管理员，用于需要第二个可用超管的测试场景（TC-8.5-002 等）
(6, 'superadmin2', '$2a$10$zWvoBGCc0qyD0u277NplHeYapfWS2PUMOKUpGLU0vWu.9Hz0dHdHi', '超级管理员2', '13800000002', 'superadmin2@bank.com', 'ADMIN', 1, 'ACTIVE');

-- ============================================
-- 2. 员工数据 (密码已使用BCrypt加密)
-- ============================================
-- 注意: 所有员工密码都是 "employee123456" (BCrypt加密)
INSERT INTO `employee` (`username`, `password`, `name`, `phone`, `email`, `sex`, `birth`, `department`, `position`, `hire_date`, `role`, `status`) VALUES
('E001', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '李明',   '13900139001', 'liming@bank.com',     '男', '1990-05-15', '客户服务部',   '客户经理',   '2020-03-01', 'EMPLOYEE', 'ACTIVE'),
('E002', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '王芳',   '13900139002', 'wangfang@bank.com',   '女', '1992-08-20', '风险管理部',   '风控专员',   '2021-06-15', 'EMPLOYEE', 'ACTIVE'),
('E003', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '张伟',   '13900139003', 'zhangwei@bank.com',   '男', '1988-12-10', '信贷部',       '信贷员',     '2019-01-10', 'EMPLOYEE', 'ACTIVE'),
('E004', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '刘娜',   '13900139004', 'liuna@bank.com',      '女', '1995-03-25', '市场部',       '市场专员',   '2022-09-01', 'EMPLOYEE', 'ACTIVE'),
('E005', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '赵强',   '13900139005', 'zhaoqiang@bank.com',  '男', '1991-07-12', '技术部',       'Java工程师', '2021-03-15', 'EMPLOYEE', 'ACTIVE'),
('E006', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '孙丽',   '13900139006', 'sunli@bank.com',      '女', '1993-11-08', '人力资源部',   'HR专员',     '2022-01-20', 'EMPLOYEE', 'ACTIVE'),
('E007', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '周杰',   '13900139007', 'zhoujie@bank.com',    '男', '1989-04-30', '财务部',       '会计',       '2020-09-10', 'EMPLOYEE', 'ACTIVE'),
('E008', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '吴静',   '13900139008', 'wujing@bank.com',     '女', '1994-06-18', '客户服务部',   '客服主管',   '2021-11-05', 'EMPLOYEE', 'ACTIVE'),
('E009', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '郑浩',   '13900139009', 'zhenghao@bank.com',   '男', '1990-09-22', '风险管理部',   '风险经理',   '2020-05-12', 'EMPLOYEE', 'ACTIVE'),
('E010', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '陈梅',   '13900139010', 'chenmei@bank.com',    '女', '1992-02-14', '市场部',       '市场经理',   '2021-07-01', 'EMPLOYEE', 'ACTIVE'),
('E011', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '林浩',   '13900139011', 'linhao@bank.com',     '男', '1996-04-11', '信贷部',       '信贷主管',   '2023-02-01', 'EMPLOYEE', 'ACTIVE'),
('E012', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '黄婷',   '13900139012', 'huangting@bank.com',  '女', '1997-09-03', '技术部',       '前端工程师', '2023-07-15', 'EMPLOYEE', 'ACTIVE'),
('E013', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '许磊',   '13900139013', 'xulei@bank.com',      '男', '1993-01-28', '合规部',       '合规专员',   '2022-04-10', 'EMPLOYEE', 'ACTIVE'),
('E014', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '蒋雪',   '13900139014', 'jiangxue@bank.com',   '女', '1998-12-19', '财务部',       '财务助理',   '2023-09-01', 'EMPLOYEE', 'ACTIVE'),
('E015', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '钱博',   '13900139015', 'qianbo@bank.com',     '男', '1991-06-07', '市场部',       '产品经理',   '2020-11-20', 'EMPLOYEE', 'ACTIVE'),
-- INACTIVE状态的员工（用于测试禁用功能）
('E999', '$2a$10$xPdSwgMV1KviQRE8x0Bx..ZOs.2v1XqdwXk.HvaeB7h/691qkJmEW', '已离职员工', '13900139999', 'inactive@bank.com', '男', '1990-01-01', '已离职', '前员工', '2020-01-01', 'EMPLOYEE', 'INACTIVE');

-- ============================================
-- 3. 培训课程数据
-- ============================================
-- 状态说明：ACTIVE=正常开放选课；INACTIVE=已停用/管理员禁选
-- enrolled 必须与下方选课记录保持一致
INSERT INTO `course` (`name`, `no`, `description`, `times`, `teacher`, `location`, `start_date`, `end_date`, `capacity`, `enrolled`, `status`) VALUES
-- 进行中 / 历史课程（ACTIVE，end_date 已过，首次运行定时任务后将自动变为 INACTIVE）
('银行业务基础培训',   'C001', '面向新员工的银行业务基础知识培训，包括存款、贷款、支付结算等基本业务', '40', '陈老师', '总部培训室A',   '2025-09-01', '2025-09-15', 30,  3, 'ACTIVE'),
('风险管理与合规',     'C002', '银行风险管理体系、合规要求及实务操作培训',                           '32', '李老师', '总部培训室B',   '2025-10-01', '2025-10-10', 25,  4, 'ACTIVE'),
('客户服务技巧',       'C003', '提升客户服务质量，学习沟通技巧和客户关系维护方法',                   '24', '王老师', '分行培训中心', '2025-11-05', '2025-11-12', 40,  4, 'ACTIVE'),
-- 进行中课程（start_date 已过但 end_date 未到，ACTIVE；E001 未选，用于TC-3.6-001 报名测试）
-- 注：start_date 已过 → 报名可成功但无法退课（TC-3.7-204 前置准备）
('金融产品知识',       'C004', '各类金融产品介绍、营销技巧及典型案例分析',                           '36', '赵老师', '总部培训室A',   '2026-03-10', '2026-04-20', 35,  2, 'ACTIVE'),
-- 即将开课（未来，ACTIVE；E001 有 DROPPED 记录，用于TC-3.6-002 重新选课测试）
('数字化银行转型',     'C005', '数字化时代银行业务转型路径与金融科技创新实践',                       '28', '孙老师', '线上培训',     '2026-04-25', '2026-05-03', 50,  3, 'ACTIVE'),
-- 即将开课（ACTIVE，未来日期）
('反洗钱与合规培训',   'C006', '反洗钱法律法规解读、可疑交易识别与内控合规实务',                   '20', '张合规', '总部合规室',   '2026-01-10', '2026-12-15', 30,  2, 'ACTIVE'),
('金融科技与区块链',   'C007', '区块链技术原理、数字货币发展趋势及金融科技前沿应用',               '16', '刘工程师', '线上培训',   '2026-05-01', '2026-05-04', 60,  2, 'ACTIVE'),
('信贷风险评估实务',   'C008', '信贷业务全流程风险识别、评估模型与不良资产处置案例',               '32', '陈信贷', '分行培训中心', '2026-04-20', '2026-04-27', 20,  1, 'ACTIVE'),
-- 满员课程（enrolled = capacity，ACTIVE，测试报名拦截）
('新员工入职培训',     'C009', '银行文化、规章制度、基础业务流程及安全合规入职必修课程',           '8',  '人资培训师', '总部大会议室', '2026-03-25', '2026-03-26', 5,   5, 'ACTIVE'),
-- 线下精品小班（容量小，已有报名）
('私人银行业务实务',   'C010', '高净值客户开发、资产配置与私行产品深度解析',                       '24', '郑私银', '贵宾培训厅',   '2026-06-01', '2026-06-06', 10,  2, 'ACTIVE'),
-- 停用课程（INACTIVE，管理员禁选）
('跨境支付与外汇业务', 'C011', '跨境业务合规流程、外汇管理条例及SWIFT报文操作实务',               '20', '周外汇', '总部国际部',   '2024-05-01', '2024-05-10', 30,  0, 'INACTIVE'),
('消费金融与个人贷款', 'C012', '消费信贷产品设计、个人贷款审批流程与坏账风控',                     '28', '钱零售', '总部培训室B',   '2024-06-10', '2024-06-17', 25,  0, 'INACTIVE');

-- ============================================
-- 4. 选课记录数据
-- ============================================
-- enrolled 统计（与上方 course 表 enrolled 字段一致，仅计 ENROLLED + COMPLETED，不计 DROPPED）：
-- C001: 3  C002: 4  C003: 4  C004: 2  C005: 3
-- C006: 2  C007: 2  C008: 1  C009: 5(满) C010: 2
-- 注：C001/C002/C003 end_date 已过，服务器启动后首次定时任务执行将自动变为 INACTIVE
INSERT INTO `employee_course` (`employee_id`, `course_id`, `status`, `score`) VALUES
-- E001 李明（客户服务部·客户经理）
(1, 1,  'COMPLETED', 88.5),
(1, 3,  'COMPLETED', 91.0),
(1, 5,  'DROPPED',   NULL),  -- 用于TC-3.6-002退课后重新选课测试
(1, 6,  'ENROLLED',  NULL),
-- E002 王芳（风险管理部·风控专员）
(2, 2,  'COMPLETED', 92.0),
(2, 4,  'ENROLLED',  NULL),
(2, 5,  'DROPPED',   NULL),  -- 用于退课/重选测试
(2, 7,  'ENROLLED',  NULL),
-- E003 张伟（信贷部·信贷员）
(3, 1,  'COMPLETED', 85.0),
(3, 5,  'ENROLLED',  NULL),
(3, 8,  'ENROLLED',  NULL),
-- E004 刘娜（市场部·市场专员）
(4, 3,  'ENROLLED',  NULL),
(4, 4,  'COMPLETED', 78.5),
-- E005 赵强（技术部·Java工程师）
(5, 2,  'ENROLLED',  NULL),
(5, 7,  'ENROLLED',  NULL),
-- E006 孙丽（人力资源部·HR专员）
(6, 3,  'COMPLETED', 95.0),
(6, 1,  'COMPLETED', 82.0),
-- E007 周杰（财务部·会计）
(7, 2,  'COMPLETED', 89.0),
(7, 5,  'ENROLLED',  NULL),
-- E008 吴静（客户服务部·客服主管）
(8, 3,  'ENROLLED',  NULL),
(8, 6,  'ENROLLED',  NULL),
-- E009 郑浩（风险管理部·风险经理）
(9, 2,  'COMPLETED', 94.5),
(9, 10, 'ENROLLED',  NULL),
-- E010 陈梅（市场部·市场经理）
(10, 5, 'ENROLLED',  NULL),
(10, 10,'ENROLLED',  NULL),
-- C009 满员课程（5人，enrolled=5=capacity，用于测试报名拦截）
(11, 9, 'ENROLLED',  NULL),
(12, 9, 'ENROLLED',  NULL),
(13, 9, 'ENROLLED',  NULL),
(14, 9, 'ENROLLED',  NULL),
(15, 9, 'ENROLLED',  NULL);

-- ============================================
-- 5. 请假申请数据
-- ============================================
INSERT INTO `leave_request` (`employee_id`, `leave_type`, `start_date`, `end_date`, `days`, `reason`, `status`, `approver_id`, `approve_time`, `approve_comment`) VALUES
(1,  'SICK',     '2025-10-20', '2025-10-21', 2.0, '感冒发烧需要休息',         'APPROVED', 2, '2025-10-19 10:30:00', '同意，注意休息'),
(2,  'PERSONAL', '2025-10-25', '2025-10-25', 1.0, '家中有事需要处理',         'PENDING',  NULL, NULL, NULL),
(3,  'ANNUAL',   '2025-11-01', '2025-11-05', 5.0, '年假休息',                 'PENDING',  NULL, NULL, NULL),
(4,  'SICK',     '2025-10-15', '2025-10-16', 2.0, '身体不适',                 'APPROVED', 2, '2025-10-14 16:00:00', '批准'),
(5,  'PERSONAL', '2025-10-18', '2025-10-18', 1.0, '办理个人事务',             'REJECTED', 2, '2025-10-17 14:00:00', '该时段人手紧张，建议调整时间'),
(6,  'ANNUAL',   '2025-11-10', '2025-11-12', 3.0, '年假出游',                 'PENDING',  NULL, NULL, NULL),
(1,  'PERSONAL', '2026-03-10', '2026-03-10', 1.0, '个人事务处理',             'PENDING',  NULL, NULL, NULL), -- id=7，供TC-4.2撤回测试用
(7,  'SICK',     '2025-12-03', '2025-12-04', 2.0, '肠胃不适就医',             'APPROVED', 3, '2025-12-02 09:00:00', '同意'),
(8,  'ANNUAL',   '2026-01-20', '2026-01-24', 5.0, '春节前年假',               'APPROVED', 2, '2026-01-15 11:00:00', '批准，注意工作交接'),
(9,  'PERSONAL', '2026-02-18', '2026-02-18', 1.0, '子女入学手续办理',         'APPROVED', 2, '2026-02-17 16:30:00', '同意'),
(10, 'SICK',     '2026-03-05', '2026-03-06', 2.0, '发烧，已就医，需居家休息', 'REJECTED', 3, '2026-03-04 17:00:00', '近期活动筹备紧张，建议居家线上办公'),
(11, 'ANNUAL',   '2026-04-01', '2026-04-03', 3.0, '清明假期延长年假',         'PENDING',  NULL, NULL, NULL),
(13, 'OTHER',    '2025-11-20', '2025-11-20', 1.0, '参加行业合规论坛',         'APPROVED', 2, '2025-11-18 10:00:00', '同意，请带回会议资料');

-- ============================================
-- 6. 缺勤记录数据
-- ============================================
INSERT INTO `absence_record` (`employee_id`, `absence_date`, `absence_type`, `reason`, `remark`) VALUES
(1,  '2025-10-10', 'LATE',   '交通堵塞',         '迟到15分钟'),
(3,  '2025-10-12', 'EARLY',  '家中突发情况',     '提前1小时离岗'),
(5,  '2025-10-15', 'LATE',   '闹钟未响',         '迟到30分钟'),
(7,  '2025-10-18', 'ABSENT', '未请假缺勤',       '全天缺勤'),
(2,  '2025-10-22', 'LATE',   '地铁故障',         '迟到10分钟'),
(4,  '2025-10-23', 'EARLY',  '身体不适',         '提前半小时离岗'),
(8,  '2025-11-05', 'LATE',   '送孩子就医',       '迟到20分钟'),
(12, '2025-11-12', 'LATE',   '公交误点',         '迟到15分钟'),
(9,  '2025-12-01', 'ABSENT', '临时外出未报备',   '下午半天缺勤'),
(6,  '2026-01-08', 'EARLY',  '家中老人突发不适', '提前2小时离岗'),
(15, '2026-02-20', 'LATE',   '高速封路绕行',     '迟到40分钟'),
(10, '2026-03-03', 'LATE',   '早会超时',         '迟到5分钟');

-- ============================================
-- 7. 通知数据
-- ============================================
INSERT INTO `notification` (`title`, `content`, `type`, `sender_id`, `target_type`, `target_id`, `target_role`, `priority`) VALUES
-- id=1: 全员系统通知，未读，用于mark-read测试(TC-6.7-002)和批量标记测试(TC-6.8-001)
('系统上线通知', '银行员工培训管理系统正式上线，请各位员工及时登录并完善个人信息。', 'SYSTEM', 2, 'ALL', NULL, NULL, 'HIGH'),
-- id=2: 全员员工培训通知，未读，用于mark-read(TC-6.7-002)和批量(TC-6.8-001)
('2024年第一季度培训计划', '第一季度培训计划已发布，请查看课程信息并按时报名参加。', 'COURSE', 2, 'EMPLOYEE', NULL, NULL, 'NORMAL'),
-- id=3: 指定员工(emp1/E001)个人PERSONAL通知，未读，用于TC-6.7-001(标记自己PERSONAL通知)和TC-6.10-001删除测试
('个人培训提醒', '您报名的《客户服务技巧》课程将于下周开始，请做好准备。', 'COURSE', 2, 'PERSONAL', 1, 'EMPLOYEE', 'NORMAL'),
-- id=4: 全员高优先级系统通知，未读，用于批量删除(TC-6.11-001)
('系统维护通知', '系统将于本周六凌晨2:00-4:00进行维护升级，期间无法访问。', 'SYSTEM', 1, 'ALL', NULL, NULL, 'HIGH'),
-- id=5: 指定员工(emp1/E001)个人通知，已读（notification_read表有记录），用于TC-6.7-101(重复标记计数累加验证)和批量删除(TC-6.11-001)
('请假审批结果', '您提交的请假申请已审批通过，祝您早日康复。', 'LEAVE', 2, 'PERSONAL', 1, 'EMPLOYEE', 'NORMAL'),
-- id=6: 员工培训通知，未读，用于批量删除(TC-6.11-001)
('新课程发布', '《数字化银行转型》课程已发布，欢迎报名参加！', 'COURSE', 2, 'EMPLOYEE', NULL, NULL, 'NORMAL'),
-- id=7: 全员低优先级通知，未读，用于分页查询填充数据及TC-6.11-002单条删除测试
('月度考勤提醒', '请各部门员工注意按时签到签退，本月考勤统计将于月底进行。', 'SYSTEM', 1, 'ALL', NULL, NULL, 'LOW'),
-- id=8: 指定员工(emp3/张伟)请假审批通知，未读，用于分页查询展示覆盖场景
('请假申请审批结果', '您提交的年假申请（2025-11-01至2025-11-05）已审批通过。', 'LEAVE', 2, 'PERSONAL', 3, 'EMPLOYEE', 'NORMAL'),
-- id=9: 指定员工(emp8/吴静)缺勤记录通知，未读，用于TC-6.1-005场景展示
('缺勤记录提醒', '您于2025-10-26存在迟到记录，请注意遵守工作纪律。', 'ABSENCE', 2, 'PERSONAL', 8, 'EMPLOYEE', 'NORMAL'),
-- id=10: 所有管理员通知，未读，用于TC-6.3查询所有通知展示及TC-6.1-003场景
('管理员操作日志审计提醒', '请各管理员于本周五前完成操作日志自查并提交报告。', 'SYSTEM', 1, 'ADMIN', NULL, NULL, 'HIGH'),
-- id=11: 管理员安全提醒，未读，已让admin可见通知≥5条，确保TC-6.6-101 limit=5正确截断
('系统安全策略更新提醒', '安全部门已更新密码强度要求，请各管理员于本月内修改密码并通知所属团队。', 'SYSTEM', 1, 'ADMIN', NULL, NULL, 'HIGH'),
-- id=12: 全员低优先级通知，使admin可见通知达到6条（涵盖limit=5截断测试）
('年度培训计划公示', '2026年度培训计划已制定完成，请各部门查阅并安排员工参加相关课程。', 'COURSE', 1, 'ALL', NULL, NULL, 'NORMAL');

-- ============================================
-- 8. 通知收件记录初始数据（每条通知为目标用户生成一条 notification_read 记录）
-- is_read: 0=未读, 1=已读
-- 员工ID 1-15=ACTIVE, 16=INACTIVE(E999); 管理员ID 1-6
-- ============================================

-- id=1: ALL → 全体员工 + 全体管理员
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(1,1,'EMPLOYEE',0),(1,2,'EMPLOYEE',0),(1,3,'EMPLOYEE',0),(1,4,'EMPLOYEE',0),(1,5,'EMPLOYEE',0),
(1,6,'EMPLOYEE',0),(1,7,'EMPLOYEE',0),(1,8,'EMPLOYEE',0),(1,9,'EMPLOYEE',0),(1,10,'EMPLOYEE',0),
(1,11,'EMPLOYEE',0),(1,12,'EMPLOYEE',0),(1,13,'EMPLOYEE',0),(1,14,'EMPLOYEE',0),(1,15,'EMPLOYEE',0),
(1,16,'EMPLOYEE',0),
(1,1,'ADMIN',0),(1,2,'ADMIN',0),(1,3,'ADMIN',0),(1,4,'ADMIN',0),(1,5,'ADMIN',0),(1,6,'ADMIN',0);

-- id=2: EMPLOYEE → 全体员工
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(2,1,'EMPLOYEE',0),(2,2,'EMPLOYEE',0),(2,3,'EMPLOYEE',0),(2,4,'EMPLOYEE',0),(2,5,'EMPLOYEE',0),
(2,6,'EMPLOYEE',0),(2,7,'EMPLOYEE',0),(2,8,'EMPLOYEE',0),(2,9,'EMPLOYEE',0),(2,10,'EMPLOYEE',0),
(2,11,'EMPLOYEE',0),(2,12,'EMPLOYEE',0),(2,13,'EMPLOYEE',0),(2,14,'EMPLOYEE',0),(2,15,'EMPLOYEE',0),
(2,16,'EMPLOYEE',0);

-- id=3: PERSONAL → E001(id=1)
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(3,1,'EMPLOYEE',0);

-- id=4: ALL → 全体
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(4,1,'EMPLOYEE',0),(4,2,'EMPLOYEE',0),(4,3,'EMPLOYEE',0),(4,4,'EMPLOYEE',0),(4,5,'EMPLOYEE',0),
(4,6,'EMPLOYEE',0),(4,7,'EMPLOYEE',0),(4,8,'EMPLOYEE',0),(4,9,'EMPLOYEE',0),(4,10,'EMPLOYEE',0),
(4,11,'EMPLOYEE',0),(4,12,'EMPLOYEE',0),(4,13,'EMPLOYEE',0),(4,14,'EMPLOYEE',0),(4,15,'EMPLOYEE',0),
(4,16,'EMPLOYEE',0),
(4,1,'ADMIN',0),(4,2,'ADMIN',0),(4,3,'ADMIN',0),(4,4,'ADMIN',0),(4,5,'ADMIN',0),(4,6,'ADMIN',0);

-- id=5: PERSONAL → E001(id=1), 已读
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(5,1,'EMPLOYEE',1);

-- id=6: EMPLOYEE → 全体员工
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(6,1,'EMPLOYEE',0),(6,2,'EMPLOYEE',0),(6,3,'EMPLOYEE',0),(6,4,'EMPLOYEE',0),(6,5,'EMPLOYEE',0),
(6,6,'EMPLOYEE',0),(6,7,'EMPLOYEE',0),(6,8,'EMPLOYEE',0),(6,9,'EMPLOYEE',0),(6,10,'EMPLOYEE',0),
(6,11,'EMPLOYEE',0),(6,12,'EMPLOYEE',0),(6,13,'EMPLOYEE',0),(6,14,'EMPLOYEE',0),(6,15,'EMPLOYEE',0),
(6,16,'EMPLOYEE',0);

-- id=7: ALL → 全体
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(7,1,'EMPLOYEE',0),(7,2,'EMPLOYEE',0),(7,3,'EMPLOYEE',0),(7,4,'EMPLOYEE',0),(7,5,'EMPLOYEE',0),
(7,6,'EMPLOYEE',0),(7,7,'EMPLOYEE',0),(7,8,'EMPLOYEE',0),(7,9,'EMPLOYEE',0),(7,10,'EMPLOYEE',0),
(7,11,'EMPLOYEE',0),(7,12,'EMPLOYEE',0),(7,13,'EMPLOYEE',0),(7,14,'EMPLOYEE',0),(7,15,'EMPLOYEE',0),
(7,16,'EMPLOYEE',0),
(7,1,'ADMIN',0),(7,2,'ADMIN',0),(7,3,'ADMIN',0),(7,4,'ADMIN',0),(7,5,'ADMIN',0),(7,6,'ADMIN',0);

-- id=8: PERSONAL → E003(id=3)
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(8,3,'EMPLOYEE',0);

-- id=9: PERSONAL → E008(id=8)
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(9,8,'EMPLOYEE',0);

-- id=10: ADMIN → 全体管理员
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(10,1,'ADMIN',0),(10,2,'ADMIN',0),(10,3,'ADMIN',0),(10,4,'ADMIN',0),(10,5,'ADMIN',0),(10,6,'ADMIN',0);

-- id=11: ADMIN → 全体管理员
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(11,1,'ADMIN',0),(11,2,'ADMIN',0),(11,3,'ADMIN',0),(11,4,'ADMIN',0),(11,5,'ADMIN',0),(11,6,'ADMIN',0);

-- id=12: ALL → 全体
INSERT INTO `notification_read` (`notification_id`, `user_id`, `role`, `is_read`) VALUES
(12,1,'EMPLOYEE',0),(12,2,'EMPLOYEE',0),(12,3,'EMPLOYEE',0),(12,4,'EMPLOYEE',0),(12,5,'EMPLOYEE',0),
(12,6,'EMPLOYEE',0),(12,7,'EMPLOYEE',0),(12,8,'EMPLOYEE',0),(12,9,'EMPLOYEE',0),(12,10,'EMPLOYEE',0),
(12,11,'EMPLOYEE',0),(12,12,'EMPLOYEE',0),(12,13,'EMPLOYEE',0),(12,14,'EMPLOYEE',0),(12,15,'EMPLOYEE',0),
(12,16,'EMPLOYEE',0),
(12,1,'ADMIN',0),(12,2,'ADMIN',0),(12,3,'ADMIN',0),(12,4,'ADMIN',0),(12,5,'ADMIN',0),(12,6,'ADMIN',0);

-- ============================================
-- 9. 文件类别数据
-- ============================================
INSERT INTO `training_category` (`name`, `description`, `sort_order`) VALUES
('规章制度', '银行内部各类规章制度文件', 1),
('合规培训', '合规法规相关培训资料', 2),
('业务规范', '各业务线操作规范文件', 3),
('业务培训', '各类业务技能培训材料', 4),
('案例分析', '典型案例分析与总结', 5),
('技术文档', '系统技术说明文档', 6),
('入职培训', '新员工入职指引材料', 7);

-- ============================================
-- 10. 培训文件数据
-- ============================================
INSERT INTO `training_file` (`title`, `file_name`, `file_path`, `file_type`, `file_size`, `category_id`, `description`, `uploader_id`, `download_count`) VALUES
('银行员工手册', '员工手册2024.pdf', '../files/handbook.pdf', 'PDF', 1048576, 1, '2024年版银行员工手册', 1, 0),
('反洗钱培训资料', '反洗钱培训.pptx', '../files/anti_money_laundering.pptx', 'PPT', 2048576, 2, '反洗钱法律法规及实务操作指南', 1, 0),
('客户服务标准', '服务标准.docx', '../files/service_standard.docx', 'WORD', 1536000, 3, '银行客户服务标准操作流程', 1, 0),
('风险管理制度', '风险管理制度.pdf', '../files/risk_management.pdf', 'PDF', 2048576, 1, '银行风险管理相关制度文件', 1, 15),
('产品培训手册', '产品培训手册.docx', '../files/product_training.docx', 'WORD', 1536000, 4, '各类金融产品详细介绍', 3, 23),
('客户服务案例集', '客户服务案例.pptx', '../files/service_cases.pptx', 'PPT', 5242880, 5, '优秀客户服务案例汇编', 1, 45),
('数字化转型方案', '数字化转型.pdf', '../files/digital_transform.pdf', 'PDF', 3145728, 6, '银行数字化转型实施方案', 3, 8),
('新员工入职指南', '新员工指南.pdf', '../files/onboarding.pdf', 'PDF', 1048576, 7, '新员工入职流程及注意事项', 1, 67);

-- ============================================
-- 11. 数据库备份配置数据
-- ============================================
INSERT INTO `database_backup_config` (`enabled`, `interval_days`, `last_backup_time`) VALUES
(1, 7, NULL);

-- ============================================
-- 第三部分: 数据验证
-- ============================================

-- 显示所有表的数据统计
SELECT '数据统计' AS '===== 初始化完成 =====';
SELECT '' AS '';

SELECT '管理员数量' AS 统计项, COUNT(*) AS 数量 FROM `admin`
UNION ALL
SELECT '员工数量', COUNT(*) FROM `employee`
UNION ALL
SELECT '课程数量', COUNT(*) FROM `course`
UNION ALL
SELECT '选课记录', COUNT(*) FROM `employee_course`
UNION ALL
SELECT '请假申请', COUNT(*) FROM `leave_request`
UNION ALL
SELECT '缺勤记录', COUNT(*) FROM `absence_record`
UNION ALL
SELECT '通知数量', COUNT(*) FROM `notification`
UNION ALL
SELECT '培训文件', COUNT(*) FROM `training_file`
UNION ALL
SELECT '文件类别', COUNT(*) FROM `training_category`
UNION ALL
SELECT '数据库备份配置', COUNT(*) FROM `database_backup_config`;

SELECT '' AS '';
SELECT '测试账号信息' AS '===== 登录凭证 =====';
SELECT '' AS '';

-- 显示测试账号
SELECT 
    '管理员' AS 用户类型,
    username AS 工号,
    name AS 姓名,
    CASE 
        WHEN is_super = 1 THEN 'admin (超级管理员)'
        ELSE 'admin (普通管理员)'
    END AS 密码,
    status AS 状态
FROM admin
UNION ALL
SELECT 
    '员工' AS 用户类型,
    username AS 工号,
    name AS 姓名,
    'employee123456' AS 密码,
    status AS 状态
FROM employee
ORDER BY 
    CASE 用户类型 WHEN '管理员' THEN 1 ELSE 2 END,
    工号;

SELECT '' AS '';
SELECT '✅ 数据库初始化完成！' AS 状态;
SELECT '✅ 所有密码已使用BCrypt加密' AS 安全;
SELECT '✅ 可以启动Spring Boot项目进行测试' AS 提示;

-- ============================================================================
-- 初始化完成
-- ============================================================================
-- 下一步操作:
-- 1. 启动Redis: net start Redis
-- 2. 编译项目: cd springboot && mvn clean compile
-- 3. 启动项目: mvn spring-boot:run
-- 4. Postman测试登录:
--    POST http://localhost:8888/api/auth/login
--    Body: {"username":"admin","password":"admin123456","role":"ADMIN"}
-- ============================================================================
