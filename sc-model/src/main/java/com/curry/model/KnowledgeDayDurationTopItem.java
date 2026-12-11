package com.curry.model;

import lombok.Data;

/** 知识速记-单日耗时排行条目（非持久化） */
@Data
public class KnowledgeDayDurationTopItem {

    /** 日期 yyyy-MM-dd */
    private String date;

    /** 当日有效刷题耗时（秒） */
    private Integer value;
}
