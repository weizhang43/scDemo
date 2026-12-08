-- 快递公司字典（复用 sys_dict_data）
-- 字典类型编码：express_company
-- dict_value 与 dict_label 同为快递公司名：t_order.shipping_company 存展示名，兼容历史自由文本数据
INSERT INTO `sys_dict_type` (`dict_name`, `dict_type`, `status`, `create_time`, `update_time`, `remark`)
SELECT '快递公司', 'express_company', 1, NOW(), NOW(), '订单发货-快递公司'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_type` WHERE `dict_type` = 'express_company');

INSERT INTO `sys_dict_data` (`dict_type`, `dict_label`, `dict_value`, `sort_order`, `status`, `create_time`, `update_time`)
SELECT * FROM (
  SELECT 'express_company' AS dict_type, '顺丰速运'   AS dict_label, '顺丰速运'   AS dict_value, 1  AS sort_order, 1 AS status, NOW() AS create_time, NOW() AS update_time
  UNION ALL SELECT 'express_company', '中通快递',   '中通快递',   2,  1, NOW(), NOW()
  UNION ALL SELECT 'express_company', '圆通速递',   '圆通速递',   3,  1, NOW(), NOW()
  UNION ALL SELECT 'express_company', '韵达快递',   '韵达快递',   4,  1, NOW(), NOW()
  UNION ALL SELECT 'express_company', '申通快递',   '申通快递',   5,  1, NOW(), NOW()
  UNION ALL SELECT 'express_company', '京东物流',   '京东物流',   6,  1, NOW(), NOW()
  UNION ALL SELECT 'express_company', '极兔速递',   '极兔速递',   7,  1, NOW(), NOW()
  UNION ALL SELECT 'express_company', 'EMS中国邮政', 'EMS中国邮政', 8,  1, NOW(), NOW()
  UNION ALL SELECT 'express_company', '德邦快递',   '德邦快递',   9,  1, NOW(), NOW()
  UNION ALL SELECT 'express_company', '菜鸟速递',   '菜鸟速递',   10, 1, NOW(), NOW()
) t
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict_data` d WHERE d.`dict_type` = 'express_company' AND d.`dict_value` = t.`dict_value`
);
