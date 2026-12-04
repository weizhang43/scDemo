package com.curry.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Date;

@Data
@TableName("t_sport_checkin")
public class SportCheckin {

    @TableId(value = "id", type = IdType.AUTO)
    @JsonProperty("id")
    private Long id;

    @JsonProperty("userId")
    @TableField("user_id")
    private Long userId;

    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @JsonProperty("checkinDate")
    @TableField("checkin_date")
    private Date checkinDate;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonProperty("submitTime")
    @TableField("submit_time")
    private Date submitTime;

    @JsonProperty("sportTypeCode")
    @TableField("sport_type_code")
    private String sportTypeCode;

    @JsonProperty("sportDuration")
    @TableField("sport_duration")
    private Integer sportDuration;

    @JsonProperty("note")
    @TableField("note")
    private String note;

    /** 1 正常 0 软删 */
    @JsonProperty("status")
    @TableField("status")
    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonProperty("createTime")
    @TableField("create_time")
    private Date createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonProperty("updateTime")
    @TableField("update_time")
    private Date updateTime;
}
