package com.example.service;

import com.example.exception.CustomException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * 邮箱服务Service
 * Email Service
 * 
 * 功能说明：
 * 1. 生成验证码
 * 2. 发送邮件
 * 3. 验证验证码
 * 4. 使用Redis存储验证码（5分钟有效期）
 */
@Service
public class EmailService {

    @Autowired
    private RedisTemplate<String, String> redisTemplate;
    
    @Autowired(required = false)
    private JavaMailSender mailSender;
    
    @Value("${spring.mail.username:}")
    private String fromEmail;
    
    @Value("${email.enabled:false}")
    private boolean emailEnabled;

    private static final String REDIS_KEY_PREFIX = "verification:";
    private static final int CODE_EXPIRE_MINUTES = 5;
    private static final int CODE_LENGTH = 6;

    /**
     * 生成6位数字验证码
     */
    private String generateVerificationCode() {
        Random random = new Random();
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(random.nextInt(10));
        }
        return code.toString();
    }

    /**
     * 发送验证码到邮箱
     * @param email 邮箱地址
     * @return 生成的验证码
     */
    public String sendVerificationCode(String email) {
        // 参数验证
        if (email == null || email.trim().isEmpty()) {
            throw new CustomException("邮箱地址不能为空");
        }

        // 简单的邮箱格式验证
        if (!email.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            throw new CustomException("邮箱格式不正确");
        }

        // 生成验证码
        String code = generateVerificationCode();

        // 存储到Redis
        String redisKey = REDIS_KEY_PREFIX + email;
        redisTemplate.opsForValue().set(redisKey, code, CODE_EXPIRE_MINUTES, TimeUnit.MINUTES);

        // 发送邮件（如果配置了邮件服务）
        if (emailEnabled && mailSender != null && fromEmail != null && !fromEmail.isEmpty()) {
            try {
                sendEmailWithCode(email, code);
            } catch (Exception e) {
                System.err.println("邮件发送失败: " + e.getMessage());
                // 邮件发送失败不影响验证码生成，仍然返回验证码
                // 在开发环境可以从日志中查看验证码
            }
        } else {
            // 开发环境：邮件服务未配置，直接返回验证码
            System.out.println("==============================");
            System.out.println("邮件服务未启用，验证码: " + code);
            System.out.println("目标邮箱: " + email);
            System.out.println("有效期: " + CODE_EXPIRE_MINUTES + " 分钟");
            System.out.println("==============================");
        }

        return code;
    }
    
    /**
     * 发送包含验证码的邮件
     * @param toEmail 收件人邮箱
     * @param code 验证码
     */
    private void sendEmailWithCode(String toEmail, String code) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(toEmail);
        message.setSubject("【银行员工培训管理系统】密码重置验证码");
        message.setText(buildEmailContent(code));
        
        mailSender.send(message);
    }
    
    /**
     * 构建邮件内容
     * @param code 验证码
     * @return 邮件正文
     */
    private String buildEmailContent(String code) {
        StringBuilder content = new StringBuilder();
        content.append("尊敬的用户：\n\n");
        content.append("您好！您正在进行密码重置操作。\n\n");
        content.append("您的验证码是：").append(code).append("\n\n");
        content.append("验证码有效期为 ").append(CODE_EXPIRE_MINUTES).append(" 分钟，请及时使用。\n");
        content.append("如果这不是您本人的操作，请忽略此邮件。\n\n");
        content.append("此邮件由系统自动发送，请勿回复。\n\n");
        content.append("--------------------\n");
        content.append("银行员工培训管理系统\n");
        return content.toString();
    }
    
    /**
     * 发送通知邮件（通用方法）
     * @param toEmail 收件人邮箱
     * @param subject 邮件主题
     * @param content 邮件内容
     */
    public void sendNotificationEmail(String toEmail, String subject, String content) {
        if (!emailEnabled || mailSender == null) {
            System.out.println("邮件服务未启用，跳过发送");
            return;
        }
        
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject(subject);
            message.setText(content);
            
            mailSender.send(message);
        } catch (Exception e) {
            System.err.println("邮件发送失败: " + e.getMessage());
            // 通知邮件发送失败不抛出异常，避免影响主业务流程
        }
    }

    /**
     * 验证验证码
     * @param email 邮箱地址
     * @param code 验证码
     * @return 是否验证通过
     */
    public boolean verifyCode(String email, String code) {
        // 参数验证
        if (email == null || email.trim().isEmpty()) {
            throw new CustomException("邮箱地址不能为空");
        }
        if (code == null || code.trim().isEmpty()) {
            throw new CustomException("验证码不能为空");
        }

        // 从Redis获取验证码
        String redisKey = REDIS_KEY_PREFIX + email;
        String storedCode = redisTemplate.opsForValue().get(redisKey);

        if (storedCode == null) {
            return false; // 验证码不存在或已过期
        }

        // 验证码匹配
        if (storedCode.equals(code)) {
            // 验证成功后删除验证码
            redisTemplate.delete(redisKey);
            return true;
        }

        return false;
    }

    /**
     * 检查是否有有效的验证码
     * @param email 邮箱地址
     * @return 是否存在有效验证码
     */
    public boolean hasValidCode(String email) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }

        String redisKey = REDIS_KEY_PREFIX + email;
        String code = redisTemplate.opsForValue().get(redisKey);
        return code != null && !code.trim().isEmpty();
    }

    /**
     * 删除验证码
     * @param email 邮箱地址
     */
    public void deleteCode(String email) {
        if (email != null && !email.trim().isEmpty()) {
            String redisKey = REDIS_KEY_PREFIX + email;
            redisTemplate.delete(redisKey);
        }
    }

    /**
     * 获取剩余有效时间（秒）
     * @param email 邮箱地址
     * @return 剩余时间（秒），如果不存在返回0
     */
    public long getExpireTime(String email) {
        if (email == null || email.trim().isEmpty()) {
            return 0;
        }

        String redisKey = REDIS_KEY_PREFIX + email;
        Long expire = redisTemplate.getExpire(redisKey, TimeUnit.SECONDS);
        return expire != null ? expire : 0;
    }
}
