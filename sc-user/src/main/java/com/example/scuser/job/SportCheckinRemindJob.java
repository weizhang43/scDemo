package com.example.scuser.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.curry.model.SportCheckin;
import com.curry.model.User;
import com.example.scuser.mapper.SportCheckinMapper;
import com.example.scuser.mapper.UserMapper;
import com.example.scuser.util.MailUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/**
 * 运动打卡晚间提醒：每天 22:00（GMT+8）检查固定账号当天是否打卡，未打卡则从系统邮箱发提醒邮件。
 * 目标账号与收件邮箱为演示用固定配置，可用 sport.checkin.remind.* 覆盖。
 */
@Component
public class SportCheckinRemindJob {

    private static final Logger LOGGER = LoggerFactory.getLogger(SportCheckinRemindJob.class);

    private static final ZoneId ZONE = ZoneId.of("GMT+8");
    private static final int STATUS_NORMAL = 1;

    /** 提醒检测的目标账号（t_user.u_name） */
    @Value("${sport.checkin.remind.target-username:1602043766@qq.com}")
    private String targetUsername;

    /** 提醒收件邮箱 */
    @Value("${sport.checkin.remind.mail-to:1830679726@qq.com}")
    private String mailTo;

    @Autowired
    private SportCheckinMapper sportCheckinMapper;

    private static final Integer SPORT_USER_ID = 0;

    @Autowired
    private MailUtil mailUtil;

    @Scheduled(cron = "0 0 20 * * ?", zone = "GMT+8")
    public void remindUncheckedToday() {
        try {
            LocalDate today = LocalDate.now(ZONE);
            Date todayStart = Date.from(today.atStartOfDay(ZONE).toInstant());
            Long cnt = sportCheckinMapper.selectCount(new LambdaQueryWrapper<SportCheckin>()
                    .eq(SportCheckin::getUserId, SPORT_USER_ID)
                    .eq(SportCheckin::getStatus, STATUS_NORMAL)
                    .eq(SportCheckin::getCheckinDate, todayStart));
            if (cnt != null && cnt > 0) {
                return;
            }
            String subject = "【未打卡提醒】";
            String text = "你好：\n"
                    + "今天(" + today + ")还没有完成运动打卡，别让连续记录断在今天。";
            mailUtil.sendTo(mailTo, subject, text);
            LOGGER.info("运动打卡提醒已发送至 {}（目标账号 {} 当天未打卡）", mailTo, targetUsername);
        } catch (Exception e) {
            LOGGER.error("运动打卡提醒发送失败 target={} mailTo={}", targetUsername, mailTo, e);
        }
    }
}
