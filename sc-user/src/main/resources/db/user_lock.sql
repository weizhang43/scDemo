-- t_user 新增字段：登录失败分级锁定
-- login_fail_count  累计失败次数，登录成功后清零
-- lock_until         锁定截止毫秒时间戳，0 表示未锁
-- manual_unlock      1=需管理员手动解封（累计失败达到上限），0=未触发
ALTER TABLE `t_user`
  ADD COLUMN `login_fail_count` INT          NOT NULL DEFAULT 0 COMMENT '累计登录失败次数，成功清零' AFTER `u_type`,
  ADD COLUMN `lock_until`        BIGINT       NOT NULL DEFAULT 0 COMMENT '锁定截止毫秒时间戳，0=未锁'      AFTER `login_fail_count`,
  ADD COLUMN `manual_unlock`     INT          NOT NULL DEFAULT 0 COMMENT '1=需管理员手动解封'              AFTER `lock_until`;
