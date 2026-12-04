-- 运动打卡表
-- 设计文档：单日可多条（模式A），软删 status=0
CREATE TABLE IF NOT EXISTS `t_sport_checkin` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL DEFAULT 0 COMMENT '用户ID，匿名=0',
  `checkin_date` DATE NOT NULL COMMENT '打卡日期',
  `submit_time` DATETIME NOT NULL COMMENT '提交时间（服务端）',
  `sport_type_code` VARCHAR(32) NOT NULL COMMENT '运动类型编码',
  `sport_duration` INT DEFAULT NULL COMMENT '运动时长（分钟）',
  `note` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1正常 0软删',
  `create_time` DATETIME NOT NULL COMMENT '创建时间',
  `update_time` DATETIME NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_date` (`user_id`, `checkin_date`),
  KEY `idx_user_status_date` (`user_id`, `status`, `checkin_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运动打卡表';

-- 运动类型字典（复用 sys_dict_data）
-- 字典类型编码：sport_type
INSERT INTO `sys_dict_type` (`dict_name`, `dict_type`, `status`, `create_time`, `update_time`, `remark`)
SELECT '运动类型', 'sport_type', 1, NOW(), NOW(), '运动打卡-运动类型'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'sport_type');

INSERT INTO `sys_dict_data` (`dict_type`, `dict_label`, `dict_value`, `sort_order`, `status`, `create_time`, `update_time`)
SELECT * FROM (
  SELECT 'sport_type' AS dict_type, '跑步'     AS dict_label, 'run'       AS dict_value, 1 AS sort_order, 1 AS status, NOW() AS create_time, NOW() AS update_time
  UNION ALL SELECT 'sport_type', '快走',     'walk',      2, 1, NOW(), NOW()
  UNION ALL SELECT 'sport_type', '骑行',     'cycle',     3, 1, NOW(), NOW()
  UNION ALL SELECT 'sport_type', '力量训练', 'strength',  4, 1, NOW(), NOW()
  UNION ALL SELECT 'sport_type', '跳绳',     'jump-rope', 5, 1, NOW(), NOW()
  UNION ALL SELECT 'sport_type', '瑜伽',     'yoga',      6, 1, NOW(), NOW()
  UNION ALL SELECT 'sport_type', '游泳',     'swim',      7, 1, NOW(), NOW()
  UNION ALL SELECT 'sport_type', '羽毛球',   'badminton', 8, 1, NOW(), NOW()
  UNION ALL SELECT 'sport_type', '其他',     'other',     99, 1, NOW(), NOW()
) t
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict_data` d WHERE d.`dict_type` = 'sport_type' AND d.`dict_value` = t.`dict_value`
);
