package com.curry.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/** 知识速记-学习统计页首屏聚合结果（非持久化） */
@Data
public class KnowledgeStatsOverview {

    /** 近七天每日统计 */
    @JsonProperty("daily")
    private List<KnowledgeDailyStat> daily;

    /** 标签维度统计 */
    @JsonProperty("tag")
    private List<KnowledgeTagDetailStat> tag;

    /** 题目 TOP10 排行 */
    @JsonProperty("top")
    private KnowledgeQuestionTopStat top;

    /** 单日学习耗时 TOP10（按日期） */
    @JsonProperty("dayDurationTop")
    private List<KnowledgeDayDurationTopItem> dayDurationTop;

    /** 指定日期（默认今日）的单日统计 */
    @JsonProperty("day")
    private KnowledgeDailyStat day;

    /** 指定日期前一日统计，用于环比 */
    @JsonProperty("prevDay")
    private KnowledgeDailyStat prevDay;
}
