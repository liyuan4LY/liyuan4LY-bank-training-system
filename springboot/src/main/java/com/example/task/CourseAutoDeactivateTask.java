package com.example.task;

import com.example.mapper.CourseMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 课程自动停用定时任务
 *
 * 功能说明：
 * 每天凌晨 00:05 自动检查已结束的课程（end_date < 当前日期），
 * 将状态仍为 ACTIVE 的过期课程批量改为 INACTIVE，
 * 防止员工对已结束课程报名。
 */
@Component
public class CourseAutoDeactivateTask {

    private static final Logger log = LoggerFactory.getLogger(CourseAutoDeactivateTask.class);

    @Autowired
    private CourseMapper courseMapper;

    /**
     * 每天 00:05 执行：停用所有 end_date 已过的 ACTIVE 课程
     * cron: 秒 分 时 日 月 周
     */
    // 如需立即触发任务而不等凌晨，可临时将 cron 表达式改为 `0 */1 * * * *`（每分钟执行一次），验证后改回 `0 5 0 * * *`。
    @Scheduled(cron = "0 */1 * * * *")
    public void deactivateExpiredCourses() {
        log.info("[CourseAutoDeactivate] 开始检查过期课程，当前日期：{}", LocalDate.now());
        int count = courseMapper.deactivateExpiredCourses();
        if (count > 0) {
            log.info("[CourseAutoDeactivate] 已将 {} 门过期课程自动停用（ACTIVE → INACTIVE）", count);
        } else {
            log.info("[CourseAutoDeactivate] 无过期课程需要停用");
        }
    }
}
