package com.example.scuser.service;

import response.ResponseDto;

import java.util.Map;

/**
 * 图形验证码服务：生成图形验证码图片（base64 data URI）+ 校验。
 * <p>用于登录等场景的机器人/暴力破解防护。</p>
 */
public interface CaptchaService {

    /**
     * 生成一张新的图形验证码，返回 captchaKey + base64 data URI。
     *
     * @return ResponseDto.daoResult = Map{ captchaKey, img }
     */
    ResponseDto<Map<String, Object>> generate();

    /**
     * 校验验证码，通过返回 null，否则返回错误提示。
     * <p>校验通过或过期后均会移除条目，保证一次性使用。</p>
     *
     * @param captchaKey  generate 返回的 key
     * @param captchaCode 用户输入的验证码
     * @return null 表示通过，否则为错误提示
     */
    String verify(String captchaKey, String captchaCode);
}
