package com.example.service;

import com.aliyun.auth.credentials.Credential;
import com.aliyun.auth.credentials.provider.StaticCredentialProvider;
import com.aliyun.sdk.service.dypnsapi20170525.AsyncClient;

import com.aliyun.sdk.service.dypnsapi20170525.models.SendSmsVerifyCodeRequest;
import com.aliyun.sdk.service.dypnsapi20170525.models.SendSmsVerifyCodeResponse;
import com.example.exception.CustomException;
import darabonba.core.client.ClientOverrideConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 短信验证码服务
 *
 * 集成阿里云号码认证服务（dypnsapi）：
 * - 后端自行生成 6 位验证码，通过 SendSmsVerifyCode API 发送
 * - 发送成功后将验证码存入 Redis（5 分钟 TTL），验证时统一从 Redis 核验
 * ⚖️  Region 必须为 ap-southeast-1（新加坡），赠送模板在此地域下可用
 * ⚠️  RAM 子用户需授予 AliyunDypnsFullAccess 策略，否则报 403
 *
 * 开发环境：若 sms.enabled=false 或未配置密钥，则回退为控制台打印验证码 + Redis 存储
 */
@Service
public class SmsService {

    private static final Logger logger = LoggerFactory.getLogger(SmsService.class);

    @Value("${aliyun.sms.access-key-id:}")
    private String accessKeyId;

    @Value("${aliyun.sms.access-key-secret:}")
    private String accessKeySecret;

    @Value("${aliyun.sms.sign-name:}")
    private String signName;

    @Value("${aliyun.sms.template-code:}")
    private String templateCode;

    @Value("${aliyun.sms.enabled:false}")
    private boolean smsEnabled;

    @javax.annotation.Resource
    private org.springframework.data.redis.core.RedisTemplate<String, String> redisTemplate;

    private static final String REDIS_KEY_PREFIX = "sms:code:";
    private static final int CODE_EXPIRE_MINUTES = 5;
    private static final int CODE_LENGTH = 6;

    /**
     * 发送短信验证码
     *
     * @param phone 手机号
     * @return 验证码（开发环境返回明文用于调试，生产环境返回 null）
     */
    public String sendVerificationCode(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            throw new CustomException("手机号不能为空");
        }
        if (!phone.matches("^1[3-9]\\d{9}$")) {
            throw new CustomException("手机号格式不正确");
        }

        if (smsEnabled && isAliyunConfigured()) {
            return sendViaAliyun(phone);
        } else {
            return sendViaFallback(phone);
        }
    }

    /**
     * 验证验证码：无论是否启用阿里云，发送成功后均已存入 Redis，统一从 Redis 核验。
     */
    public boolean verifyCode(String phone, String code) {
        if (phone == null || phone.trim().isEmpty()) {
            throw new CustomException("手机号不能为空");
        }
        if (code == null || code.trim().isEmpty()) {
            throw new CustomException("验证码不能为空");
        }
        return verifyViaFallback(phone, code);
    }

    // ==================== 阿里云 dypnsapi 通道 ====================

    private String sendViaAliyun(String phone) {
        String code = generateCode();
        AsyncClient client = null;
        try {
            client = createAliyunClient();
            SendSmsVerifyCodeRequest request = SendSmsVerifyCodeRequest.builder()
                    .phoneNumber(phone)
                    .signName(signName)
                    .templateCode(templateCode)
                    // 传入后端自己生成的 code 和模板中的 min
                    .templateParam(String.format("{\"code\":\"%s\",\"min\":\"%d\"}", code, CODE_EXPIRE_MINUTES))
                    .codeLength(Long.valueOf(CODE_LENGTH))
                    .validTime(Long.valueOf(CODE_EXPIRE_MINUTES * 60))
                    .codeType(1L)
                    .duplicatePolicy(1L)
                    .build();

            SendSmsVerifyCodeResponse response = client.sendSmsVerifyCode(request).get();

            if ("OK".equals(response.getBody().getCode())) {
                // 发送成功后将验证码存入 Redis，验证时直接对比 Redis，不依赖 CheckSmsVerifyCode
                redisTemplate.opsForValue().set(
                        REDIS_KEY_PREFIX + phone, code,
                        CODE_EXPIRE_MINUTES, java.util.concurrent.TimeUnit.MINUTES);
                logger.info("短信验证码已发送至: {}", maskPhone(phone));
                return null;
            } else {
                logger.error("短信发送失败: {} - {}", response.getBody().getCode(), response.getBody().getMessage());
                throw new CustomException("短信发送失败，请稍后重试");
            }
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            logger.error("阿里云短信服务调用失败: ", e);
            throw new CustomException("短信服务暂不可用，请稍后重试");
        } finally {
            if (client != null) client.close();
        }
    }

    private AsyncClient createAliyunClient() {
        StaticCredentialProvider provider = StaticCredentialProvider.create(
                Credential.builder()
                        .accessKeyId(accessKeyId)
                        .accessKeySecret(accessKeySecret)
                        .build());
        return AsyncClient.builder()
                .region("ap-southeast-1")  // 新加坡—赠送模板在此地域可用
                .credentialsProvider(provider)
                .overrideConfiguration(
                        ClientOverrideConfiguration.create()
                                .setEndpointOverride("dypnsapi.aliyuncs.com"))
                .build();
    }

    private boolean isAliyunConfigured() {
        return accessKeyId != null && !accessKeyId.isEmpty()
                && accessKeySecret != null && !accessKeySecret.isEmpty()
                && signName != null && !signName.isEmpty()
                && templateCode != null && !templateCode.isEmpty();
    }

    // ==================== 开发环境回退通道（Redis） ====================

    private String sendViaFallback(String phone) {
        String code = generateCode();
        redisTemplate.opsForValue().set(
                REDIS_KEY_PREFIX + phone, code,
                CODE_EXPIRE_MINUTES, java.util.concurrent.TimeUnit.MINUTES);

        logger.info("==============================");
        logger.info("短信服务未启用，验证码: {}", code);
        logger.info("目标手机: {}", phone);
        logger.info("有效期: {} 分钟", CODE_EXPIRE_MINUTES);
        logger.info("==============================");

        return code;
    }

    private boolean verifyViaFallback(String phone, String code) {
        String redisKey = REDIS_KEY_PREFIX + phone;
        String storedCode = redisTemplate.opsForValue().get(redisKey);
        if (storedCode == null) { return false; }
        if (storedCode.equals(code)) { redisTemplate.delete(redisKey); return true; }
        return false;
    }

    private String generateCode() {
        java.security.SecureRandom random = new java.security.SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }

    /**
     * 手机号掩码：139****9001
     */
    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }
}
