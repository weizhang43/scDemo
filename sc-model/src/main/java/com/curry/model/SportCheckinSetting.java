package com.curry.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Date;

/**
 * 运动打卡全局目标设置：单行配置表（主键固定 1），所有访问者共用，不区分用户。
 */
@Data
@TableName("t_sport_checkin_setting")
public class SportCheckinSetting {

    /** 全局配置行固定主键 */
    @TableId(value = "id", type = IdType.INPUT)
    @JsonProperty("id")
    private Integer id;

    @JsonProperty("weekGoalDays")
    @TableField("week_goal_days")
    private Integer weekGoalDays;

    @JsonProperty("monthGoalDays")
    @TableField("month_goal_days")
    private Integer monthGoalDays;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonProperty("createTime")
    @TableField("create_time")
    private Date createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonProperty("updateTime")
    @TableField("update_time")
    private Date updateTime;
}
