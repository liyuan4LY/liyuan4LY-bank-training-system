// 任务管理，用于数据库备份
package com.example.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;

@Service  // 标注该类是一个 Spring 服务类
public class DumpSQLService {

    // 数据库备份目录，从 application.yml 的 file.backup-dir 读取
    @Value("${file.backup-dir:../db-backup/}")
    private String backupDir;

    // 数据库备份方法
    public void dataBaseDump(String host, String port, String username, String password, String dbName, String currentDate){
        // 定义备份文件的路径（由 application.yml 配置，默认为 springboot/ 上一级的 db-backup/ 目录）
        String path = backupDir;
        // 创建一个 File 对象指向该路径
        File dir = new File(path);
        // 如果路径不存在，则创建目录
        if(!dir.exists()){
            dir.mkdirs();
        }
        // 定义备份文件名
        File file = new File(path + dbName + currentDate + ".sql");
        // 构建 mysqldump 命令
        // mysqldump -h[ip] -P[端口] -u[用户名] -p[密码] 数据库 > 导出的文件名.sql
        String cmd = "cmd /c mysqldump -h" + host + " -P" + port + " -u " + username + " -p" + password + " " + dbName + ">" + file.getAbsolutePath();
        // 打印备份命令
        System.out.println("数据库备份命令：" + cmd);
        try {
            // 执行备份命令
            Process p = Runtime.getRuntime().exec(cmd);
            // 打印备份成功的信息
            System.out.println("数据库备份成功，备份时间：" + currentDate);
            System.out.println("备份路径为：" + file.getAbsolutePath());
        } catch (IOException e) {
            // 打印备份失败的信息
            System.out.println("数据库备份失败：");
            e.printStackTrace();
        }
    }

    // 每小时备份一次数据库
    // @Scheduled(cron = "0 0 * * * *")
    // 每分钟备份一次数据库
    // @Scheduled(cron = "0 * * * * *")  // 已禁用，改用DatabaseBackupTask统一管理
    public void dump() {
        // 打印开始备份的信息
        System.out.println("开始备份数据库");
        // 获取当前日期时间，格式为 yyyyMMdd_HHmmss
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmmss");
        String currentDate = sdf.format(new Date());
        // 调用 dataBaseDump 方法进行数据库备份
        dataBaseDump("localhost", "3306", "root", "123456", "manager", currentDate);
    }
    
    /**
     * 导出数据库（供DatabaseBackupTask调用）
     */
    public void exportDatabase() {
        dump();
    }
}
