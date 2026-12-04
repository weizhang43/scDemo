-- 运动打卡全局目标设置（单行配置表，主键固定 1，不区分用户）
-- 需手动在 MySQL 执行；若已执行过旧版按 user_id 存储的表会被重建（仅默认值，无有效数据损失）
DROP TABLE IF EXISTS `t_sport_checkin_setting`;
CREATE TABLE IF NOT EXISTS `t_sport_checkin_setting` (
  `id` INT NOT NULL DEFAULT 1 COMMENT '固定 1：全局唯一配置行',
  `week_goal_days` INT NOT NULL DEFAULT 5 COMMENT '周目标天数',
  `month_goal_days` INT NOT NULL DEFAULT 20 COMMENT '月目标天数',
  `create_time` DATETIME NOT NULL COMMENT '创建时间',
  `update_time` DATETIME NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运动打卡全局目标设置表';
