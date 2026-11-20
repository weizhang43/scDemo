package com.example.scuser.service.impl;

import com.example.scuser.service.CaptchaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import response.ResponseDto;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 图形验证码服务实现：内存存储 key→code，Graphics2D 绘制 4 位字符的 PNG，base64 编码返回 data URI。
 * <p>验证码有效期 5 分钟，校验通过或过期即移除，保证一次性使用。</p>
 */
@Service
public class CaptchaServiceImpl implements CaptchaService {

    private static final Logger LOGGER = LoggerFactory.getLogger(CaptchaServiceImpl.class);

    private static final long CAPTCHA_TTL_MS = 5 * 60 * 1000L;

    /** 验证码字符池：去除易混淆 0/O/1/I/L */
    private static final char[] CHAR_POOL = "23456789ABCDEFGHJKMNPQRSTUVWXYZ".toCharArray();

    private static final int CODE_LENGTH = 4;

    private static final int IMG_WIDTH = 110;

    private static final int IMG_HEIGHT = 42;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<String, CodeEntry> store = new ConcurrentHashMap<>();

    @Override
    public ResponseDto<Map<String, Object>> generate() {
        String code = randomCode();
        String key = UUID.randomUUID().toString().replace("-", "");
        store.put(key, new CodeEntry(code, System.currentTimeMillis() + CAPTCHA_TTL_MS));
        String img = drawCaptcha(code);
        Map<String, Object> data = new HashMap<>(4);
        data.put("captchaKey", key);
        data.put("img", img);
        return ResponseDto.success(data);
    }

    @Override
    public String verify(String captchaKey, String captchaCode) {
        if (captchaKey == null || captchaKey.trim().isEmpty()
                || captchaCode == null || captchaCode.trim().isEmpty()) {
            return "请输入图形验证码";
        }
        CodeEntry entry = store.get(captchaKey);
        if (entry == null) {
            return "图形验证码已失效，请刷新后重试";
        }
        if (System.currentTimeMillis() > entry.expireAt) {
            store.remove(captchaKey);
            return "图形验证码已过期，请刷新后重试";
        }
        // 一次性：无论成功失败都移除，防止重放
        store.remove(captchaKey);
        if (!entry.code.equalsIgnoreCase(captchaCode.trim())) {
            return "图形验证码错误";
        }
        return null;
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(CHAR_POOL[RANDOM.nextInt(CHAR_POOL.length)]);
        }
        return sb.toString();
    }

    /**
     * 绘制验证码 PNG，返回 data URI（base64）。
     */
    private String drawCaptcha(String code) {
        BufferedImage image = new BufferedImage(IMG_WIDTH, IMG_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // 背景
            g.setColor(new Color(245, 246, 248));
            g.fillRect(0, 0, IMG_WIDTH, IMG_HEIGHT);
            // 干扰线
            for (int i = 0; i < 4; i++) {
                g.setColor(new Color(RANDOM.nextInt(180), RANDOM.nextInt(180), RANDOM.nextInt(180)));
                g.setStroke(new BasicStroke(1.2f));
                g.drawLine(RANDOM.nextInt(IMG_WIDTH), RANDOM.nextInt(IMG_HEIGHT),
                        RANDOM.nextInt(IMG_WIDTH), RANDOM.nextInt(IMG_HEIGHT));
            }
            // 字符
            g.setFont(new Font("Arial", Font.BOLD, 26));
            for (int i = 0; i < code.length(); i++) {
                g.setColor(new Color(20 + RANDOM.nextInt(80), 20 + RANDOM.nextInt(80), 120 + RANDOM.nextInt(120)));
                g.drawString(String.valueOf(code.charAt(i)), 12 + i * 24, 30);
            }
            // 噪点
            for (int i = 0; i < 30; i++) {
                g.setColor(new Color(RANDOM.nextInt(200), RANDOM.nextInt(200), RANDOM.nextInt(200)));
                g.fillRect(RANDOM.nextInt(IMG_WIDTH), RANDOM.nextInt(IMG_HEIGHT), 1, 1);
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "png", baos);
            String base64 = Base64.getEncoder().encodeToString(baos.toByteArray());
            return "data:image/png;base64," + base64;
        } catch (Exception e) {
            LOGGER.error("drawCaptcha failed", e);
            throw new IllegalStateException("生成验证码失败", e);
        } finally {
            g.dispose();
        }
    }

    private static class CodeEntry {
        private final String code;
        private final long expireAt;

        CodeEntry(String code, long expireAt) {
            this.code = code;
            this.expireAt = expireAt;
        }
    }
}
