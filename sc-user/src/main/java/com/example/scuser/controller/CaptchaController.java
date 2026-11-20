package com.example.scuser.controller;

import com.example.scuser.service.CaptchaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import response.ResponseDto;

import java.util.Map;

/**
 * 图形验证码接口：生成登录用的图形验证码。
 */
@RestController
@RequestMapping("/captcha")
public class CaptchaController {

    @Autowired
    private CaptchaService captchaService;

    /**
     * 生成图形验证码：返回 captchaKey + base64 data URI。
     */
    @GetMapping("/image")
    public ResponseDto<Map<String, Object>> image() {
        return captchaService.generate();
    }
}
