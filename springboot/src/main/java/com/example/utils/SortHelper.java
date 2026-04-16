package com.example.utils;

import java.util.*;

/**
 * 排序辅助工具类
 * 将前端传来的 camelCase 字段名映射到数据库 snake_case 列名，
 * 并验证是否在允许排序的白名单内，防止 SQL 注入。
 */
public class SortHelper {

    private SortHelper() {
    }

    /**
     * 构建安全的 ORDER BY 子句
     *
     * @param sortBy       前端排序字段名 (camelCase)
     * @param sortOrder    排序方向: "asc" 或 "desc"
     * @param allowedFields 允许排序的字段映射 (camelCase → snake_case)
     * @param defaultOrder 默认排序（当 sortBy 无效时使用），如 "id DESC"
     * @return 安全的 ORDER BY 字符串（不含 "ORDER BY" 关键字）
     */
    public static String buildOrderBy(String sortBy, String sortOrder,
                                       Map<String, String> allowedFields,
                                       String defaultOrder) {
        if (sortBy == null || sortBy.trim().isEmpty()) {
            return defaultOrder;
        }

        String column = allowedFields.get(sortBy.trim());
        if (column == null) {
            return defaultOrder;
        }

        String direction = "DESC";
        if (sortOrder != null && "asc".equalsIgnoreCase(sortOrder.trim())) {
            direction = "ASC";
        }

        return column + " " + direction;
    }

    // ==================== 各实体的允许排序字段 ====================

    public static final Map<String, String> EMPLOYEE_SORT_FIELDS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("id", "id");
        m.put("username", "username");
        m.put("name", "name");
        m.put("department", "department");
        m.put("position", "position");
        m.put("status", "status");
        m.put("birth", "birth");
        m.put("hireDate", "hire_date");
        m.put("phone", "phone");
        EMPLOYEE_SORT_FIELDS = Collections.unmodifiableMap(m);
    }

    public static final Map<String, String> COURSE_SORT_FIELDS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("id", "id");
        m.put("name", "name");
        m.put("no", "no");
        m.put("teacher", "teacher");
        m.put("times", "times");
        m.put("location", "location");
        m.put("capacity", "capacity");
        m.put("startDate", "start_date");
        m.put("endDate", "end_date");
        m.put("enrolled", "enrolled");
        m.put("status", "status");
        COURSE_SORT_FIELDS = Collections.unmodifiableMap(m);
    }

    public static final Map<String, String> LEAVE_REQUEST_SORT_FIELDS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("id", "id");
        m.put("leaveType", "leave_type");
        m.put("startDate", "start_date");
        m.put("endDate", "end_date");
        m.put("days", "days");
        m.put("status", "status");
        m.put("createTime", "create_time");
        m.put("employeeName", "employee_name");
        LEAVE_REQUEST_SORT_FIELDS = Collections.unmodifiableMap(m);
    }

    public static final Map<String, String> ABSENCE_RECORD_SORT_FIELDS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("id", "id");
        m.put("absenceDate", "absence_date");
        m.put("absenceType", "absence_type");
        m.put("employeeName", "employee_name");
        m.put("createTime", "create_time");
        ABSENCE_RECORD_SORT_FIELDS = Collections.unmodifiableMap(m);
    }

    public static final Map<String, String> NOTIFICATION_SORT_FIELDS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("id", "id");
        m.put("createTime", "create_time");
        m.put("priority", "FIELD(priority,'HIGH','NORMAL','LOW')");
        m.put("type", "type");
        NOTIFICATION_SORT_FIELDS = Collections.unmodifiableMap(m);
    }

    public static final Map<String, String> EMPLOYEE_COURSE_SORT_FIELDS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("enrollTime", "ec.enroll_time");
        m.put("name", "c.name");
        m.put("no", "c.no");
        m.put("teacher", "c.teacher");
        m.put("location", "c.location");
        m.put("times", "c.times");
        m.put("startDate", "c.start_date");
        m.put("endDate", "c.end_date");
        m.put("status", "ec.status");
        m.put("score", "ec.score");
        EMPLOYEE_COURSE_SORT_FIELDS = Collections.unmodifiableMap(m);
    }

    public static final Map<String, String> ADMIN_SORT_FIELDS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("id", "id");
        m.put("username", "username");
        m.put("name", "name");
        m.put("status", "status");
        m.put("isSuper", "is_super");
        ADMIN_SORT_FIELDS = Collections.unmodifiableMap(m);
    }

    public static final Map<String, String> TRAINING_FILE_SORT_FIELDS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("id", "id");
        m.put("title", "title");
        m.put("fileType", "file_type");
        m.put("fileSize", "file_size");
        m.put("category", "category");
        m.put("downloadCount", "download_count");
        m.put("createTime", "create_time");
        m.put("uploaderName", "uploader_name");
        TRAINING_FILE_SORT_FIELDS = Collections.unmodifiableMap(m);
    }

    public static final Map<String, String> ENROLLMENT_SORT_FIELDS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("id", "ec.id");
        m.put("employeeName", "e.name");
        m.put("name", "c.name");
        m.put("status", "ec.status");
        m.put("score", "ec.score");
        m.put("enrollTime", "ec.enroll_time");
        ENROLLMENT_SORT_FIELDS = Collections.unmodifiableMap(m);
    }
}
