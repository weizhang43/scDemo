package com.example.scuser.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.curry.model.Knowledge;
import com.curry.model.KnowledgeDailyStat;
import com.curry.model.KnowledgeNote;
import com.curry.model.KnowledgeQuestionTopStat;
import com.curry.model.KnowledgeTagDetailStat;
import com.curry.model.KnowledgeTagStat;
import response.ResponseDto;

import java.util.List;

public interface KnowledgeService extends IService<Knowledge> {

    ResponseDto<Knowledge> add(Knowledge knowledge);

    /** 按 id 更新知识点答案 */
    ResponseDto<Knowledge> updateAnswer(Long id, String answer);

    /** 取下一题：优先取 id 大于 currentId 的记录，没有则从头循环；tag 非空时按标签过滤；type 为范围（favorite/note/important-note/today），mastered 为掌握状态（mastered-已掌握 / all-全部 / 空-未掌握） */
    ResponseDto<Knowledge> next(Long currentId, Integer tag, String type, String mastered);

    /** 按 id 取题，用于恢复上次浏览位置；mastered 为掌握状态（mastered-已掌握 / all-全部 / 空-未掌握） */
    ResponseDto<Knowledge> getById(Long id, String type, String mastered);

    /** 按标签取题目列表（含笔记），metric 为 count/favorite/note/mastered/duration，用于统计页下钻 */
    ResponseDto<Knowledge> listByTag(Integer tag, String metric);

    /** 按关键字模糊搜索题干，返回前 20 条；tag 非空时按标签过滤；type/mastered 语义同 next */
    ResponseDto<Knowledge> search(String keyword, Integer tag, String type, String mastered);

    /** 取上一题：优先取 id 小于 currentId 的记录，没有则回到最后一题；type/mastered 语义同 next */
    ResponseDto<Knowledge> prev(Long currentId, Integer tag, String type, String mastered);

    /** 随机取一题；tag/type/mastered 非空时按当前范围过滤 */
    ResponseDto<Knowledge> random(Integer tag, String type, String mastered);

    /** 按题号（在当前筛选范围内的序号，从 1 开始）跳转到对应题；越界返回 null；type/mastered 语义同 next */
    ResponseDto<Knowledge> byIndex(Integer index, Integer tag, String type, String mastered);

    /** 查看答案时调用，累加查看次数并记录最后查看时间 */
    ResponseDto<Knowledge> view(Long id);

    /** 切换收藏状态 */
    ResponseDto<Knowledge> toggleFavorite(Long id);

    /** 忽略试题，逻辑删除 */
    ResponseDto<Knowledge> ignore(Long id);

    /** 取消掌握，把已忽略（逻辑删除）的试题恢复 */
    ResponseDto<Knowledge> unignore(Long id);

    ResponseDto<KnowledgeNote> addNote(Long knowledgeId, String content);

    ResponseDto<KnowledgeNote> updateNote(Long noteId, KnowledgeNote note);

    ResponseDto<KnowledgeNote> deleteNote(Long noteId);

    ResponseDto<KnowledgeNote> listNotes(Long knowledgeId);

    /** 按标签统计总数与已查看题数（view_count > 0 视为已学），mastered/type 过滤口径与刷题查询一致，用于标签下拉框进度展示 */
    ResponseDto<KnowledgeTagStat> tagStats(String mastered, String type);

    /** 时间维度：近七天每日刷题/收藏/笔记/掌握/耗时统计 */
    ResponseDto<KnowledgeDailyStat> dailyStats();

    /** 单日统计：按指定日期（yyyy-MM-dd）查询刷题/收藏/笔记/掌握/耗时 */
    ResponseDto<KnowledgeDailyStat> dailyStatByDate(String date);

    /** 某日某类型（view/favorite/mastered）对应的题目列表（含答案与笔记） */
    ResponseDto<Knowledge> dailyQuestions(String date, String type);

    /** 某日刷题耗时按题目聚合（秒） */
    ResponseDto<com.curry.model.KnowledgeQuestionTopItem> dailyDurationByQuestion(String date);

    /** 某日已刷题中随机取 5 道（含答案与笔记）；当日刷题数 ≤ 5 时返回空列表 */
    ResponseDto<Knowledge> dailyRandomPractice(String date);

    /** 学习统计页首屏聚合：近七天 + 标签 + TOP10 + 指定日 + 前一日 */
    ResponseDto<com.curry.model.KnowledgeStatsOverview> statsOverview(String date);

    /** 标签维度：题目数/耗时/收藏/笔记/掌握 统计 */
    ResponseDto<KnowledgeTagDetailStat> tagDetailStats();

    /** 试题维度：笔记/耗时/查看 三个 TOP10 排行 */
    ResponseDto<KnowledgeQuestionTopStat> questionTopStats();

    /** 记录一次查看行为的耗时（秒），由前端在离开题目时回传 */
    ResponseDto<Void> recordViewDuration(Long id, Integer duration);
}
