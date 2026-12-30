package com.example.scuser.service.impl;

import com.alibaba.nacos.common.utils.CollectionUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.curry.model.Knowledge;
import com.curry.model.KnowledgeAction;
import com.curry.model.KnowledgeDailyStat;
import com.curry.model.KnowledgeDayDurationTopItem;
import com.curry.model.KnowledgeNote;
import com.curry.model.KnowledgeQuestionTopItem;
import com.curry.model.KnowledgeQuestionTopStat;
import com.curry.model.KnowledgeTagDetailStat;
import com.curry.model.KnowledgeTagStat;
import com.example.scuser.mapper.KnowledgeActionMapper;
import com.example.scuser.mapper.KnowledgeMapper;
import com.example.scuser.mapper.KnowledgeNoteMapper;
import com.example.scuser.service.KnowledgeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import response.ResponseDto;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 知识速记服务：知识点的新增、顺序浏览、查看进度、收藏、忽略与笔记。
 */
@Service
public class KnowledgeServiceImpl extends ServiceImpl<KnowledgeMapper, Knowledge> implements KnowledgeService {

    private static final int STATUS_NORMAL = 1;
    private static final int STATUS_FAVORITE = 2;

    private static final int NOT_DELETED = 0;
    private static final int DELETED = 1;

    /**
     * 已收藏类型
     */
    private static final String FAVORITE_TYPE = "favorite";
    /**
     * 已添加笔记类型
     */
    private static final String NOTE_TYPE = "note";
    /**
     * 只刷重点笔记题
     */
    private static final String IMPORTANT_NOTE_TYPE = "important-note";
    /**
     * 今日已刷题（行为表当天有效查看记录）
     */
    private static final String TODAY_TYPE = "today";
    /**
     * 掌握状态参数：已掌握（逻辑删除的题）
     */
    private static final String MASTERED_FILTER = "mastered";
    /**
     * 掌握状态参数：全部（不区分掌握状态）
     */
    private static final String ALL_FILTER = "all";
    /**
     * 已收藏状态
     */
    private static final Integer COLLECT_STATUS = 2;

    /**
     * 单日收藏数：当日执行过收藏的题目数（去重），与当日收藏题目下钻列表口径一致。
     * 不用「收藏 − 取消收藏」净值：历史收藏的题当日取消后又收藏，净值会被抵消成 0
     */
    private static final String FAVORITE_COUNT_SQL =
            "count(distinct case when action = 'favorite' then knowledge_id end) as favoriteCount";

    /**
     * 已忽略试题
     */
    private static final Integer DEL_STATUS = 1;

    @Autowired
    private KnowledgeNoteMapper knowledgeNoteMapper;

    @Autowired
    private KnowledgeActionMapper knowledgeActionMapper;

    @Override
    public ResponseDto<Knowledge> add(Knowledge knowledge) {
        if (!StringUtils.hasText(knowledge.getQuestion())) {
            return ResponseDto.error("题干不能为空");
        }
        if (!StringUtils.hasText(knowledge.getAnswer())) {
            return ResponseDto.error("答案不能为空");
        }
        if (knowledge.getTag() == null || knowledge.getTag() < 1 || knowledge.getTag() > 17) {
            return ResponseDto.error("标签不合法");
        }
        Date now = new Date();
        knowledge.setId(null);
        knowledge.setStatus(STATUS_NORMAL);
        knowledge.setDelFlag(NOT_DELETED);
        knowledge.setViewCount(0);
        knowledge.setLastViewTime(null);
        knowledge.setAddTime(now);
        baseMapper.insert(knowledge);
        return ResponseDto.success(knowledge);
    }

    @Override
    public ResponseDto<Knowledge> updateAnswer(Long id, String answer) {
        if (!StringUtils.hasText(answer)) {
            return ResponseDto.error("答案不能为空");
        }
        Knowledge exist = requireExists(id);
        if (exist == null) {
            return ResponseDto.error("知识点不存在");
        }
        String safeAnswer = answer.trim();
        if (safeAnswer.length() > 20000) {
            return ResponseDto.error("答案内容过长");
        }
        Knowledge update = new Knowledge();
        update.setId(id);
        update.setAnswer(safeAnswer);
        baseMapper.updateById(update);
        return ResponseDto.success(baseMapper.selectById(id));
    }

    @Override
    public ResponseDto<Knowledge> next(Long currentId, Integer tag, String type, String mastered) {
        Long cursor = currentId == null ? 0L : currentId;
        Knowledge next = selectNextAfter(cursor, tag, type, mastered);
        // 已经刷到最后一题，则回到开头继续循环
        if (next == null) {
            next = selectNextAfter(0L, tag, type, mastered);
        }
        fillPosition(next, tag, type, mastered);
        return next == null ? ResponseDto.error("暂无知识点，请先添加") : ResponseDto.success(next);
    }

    @Override
    public ResponseDto<Knowledge> getById(Long id, String type, String mastered) {
        Knowledge knowledge = requireByType(id, mastered);
        // 单题查询同样要校验 type 筛选，避免收藏范围内取消收藏后刷新仍展示该题
        if (knowledge != null && !matchesType(knowledge, type)) {
            knowledge = null;
        }
        if (knowledge != null) {
            fillPosition(knowledge, null, type, mastered);
        }
        return knowledge == null ? ResponseDto.error("知识点不存在") : ResponseDto.success(knowledge);
    }

    /** 校验单题是否符合 type 筛选（favorite-已收藏 / note-有笔记 / important-note-重点笔记 / today-今日已刷） */
    private boolean matchesType(Knowledge knowledge, String type) {
        if (knowledge == null) {
            return false;
        }
        if (FAVORITE_TYPE.equals(type)) {
            return knowledge.getStatus() != null && knowledge.getStatus() == COLLECT_STATUS;
        }
        if (NOTE_TYPE.equals(type) || IMPORTANT_NOTE_TYPE.equals(type)) {
            LambdaQueryWrapper<KnowledgeNote> noteWrapper = new LambdaQueryWrapper<KnowledgeNote>()
                    .eq(KnowledgeNote::getKnowledgeId, knowledge.getId());
            if (IMPORTANT_NOTE_TYPE.equals(type)) {
                noteWrapper.eq(KnowledgeNote::getImportant, 1);
            }
            return knowledgeNoteMapper.selectCount(noteWrapper) > 0;
        }
        if (TODAY_TYPE.equals(type)) {
            Date[] range = todayRange();
            List<Long> ids = distinctKnowledgeIds(range[0], range[1], KnowledgeAction.ACTION_VIEW);
            return ids.contains(knowledge.getId());
        }
        return true;
    }

    @Override
    public ResponseDto<Knowledge> listByTag(Integer tag, String metric) {
        if (tag == null) {
            return ResponseDto.error("标签不能为空");
        }
        LambdaQueryWrapper<Knowledge> qw = new LambdaQueryWrapper<>();
        qw.eq(Knowledge::getTag, tag);
        // mastered 表示已掌握（逻辑删除），其余指标只看未删除的题
        if ("mastered".equals(metric)) {
            qw.eq(Knowledge::getDelFlag, DELETED);
        } else {
            qw.eq(Knowledge::getDelFlag, NOT_DELETED);
            if ("favorite".equals(metric)) {
                qw.eq(Knowledge::getStatus, STATUS_FAVORITE);
            } else if ("note".equals(metric)) {
                qw.inSql(Knowledge::getId, "select distinct knowledge_id from t_knowledge_note");
            } else if ("count".equals(metric)) {
                // 题目数量：该标签下全部未删除的题
            }
        }
        qw.orderByAsc(Knowledge::getId);
        List<Knowledge> list = baseMapper.selectList(qw);
        attachNotes(list);
        return ResponseDto.success(list);
    }

    @Override
    public ResponseDto<Knowledge> search(String keyword, Integer tag, String type, String mastered) {
        if (!StringUtils.hasText(keyword)) {
            return ResponseDto.error("关键字不能为空");
        }
        LambdaQueryWrapper<Knowledge> wrapper = baseQueryWrapper(type, mastered)
                .like(Knowledge::getQuestion, keyword.trim())
                .orderByAsc(Knowledge::getId)
                .last("LIMIT 20");
        if (tag != null) {
            wrapper.eq(Knowledge::getTag, tag);
        }
        appendTypeCondition(wrapper, type);
        return ResponseDto.success(baseMapper.selectList(wrapper));
    }

    @Override
    public ResponseDto<Knowledge> prev(Long currentId, Integer tag, String type, String mastered) {
        Long cursor = currentId == null ? Long.MAX_VALUE : currentId;
        Knowledge prev = selectPrevBefore(cursor, tag, type, mastered);
        // 已经刷到第一题，则跳到最后一题
        if (prev == null) {
            prev = selectPrevBefore(Long.MAX_VALUE, tag, type, mastered);
        }
        fillPosition(prev, tag, type, mastered);
        return prev == null ? ResponseDto.error("暂无知识点，请先添加") : ResponseDto.success(prev);
    }

    @Override
    public ResponseDto<Knowledge> random(Integer tag, String type, String mastered) {
        LambdaQueryWrapper<Knowledge> wrapper = baseQueryWrapper(type, mastered);
        if (tag != null) {
            wrapper.eq(Knowledge::getTag, tag);
        }
        appendTypeCondition(wrapper, type);
        Knowledge knowledge = baseMapper.selectOne(wrapper.last("ORDER BY RAND() LIMIT 1"));
        fillPosition(knowledge, tag, type, mastered);
        return knowledge == null ? ResponseDto.error("暂无知识点，请先添加") : ResponseDto.success(knowledge);
    }

    @Override
    public ResponseDto<Knowledge> byIndex(Integer index, Integer tag, String type, String mastered) {
        if (index == null || index < 1) {
            return ResponseDto.error("题号不合法");
        }
        LambdaQueryWrapper<Knowledge> wrapper = baseQueryWrapper(type, mastered)
                .orderByAsc(Knowledge::getId);
        if (tag != null) {
            wrapper.eq(Knowledge::getTag, tag);
        }
        appendTypeCondition(wrapper, type);
        wrapper.last("LIMIT 1 OFFSET " + (index - 1));
        Knowledge knowledge = baseMapper.selectOne(wrapper);
        if (knowledge == null) {
            return ResponseDto.error("题号超出范围");
        }
        fillPosition(knowledge, tag, type, mastered);
        return ResponseDto.success(knowledge);
    }

    @Override
    public ResponseDto<Knowledge> view(Long id) {
        Knowledge exist = requireNotDeleted(id);
        if (exist == null) {
            return ResponseDto.error("知识点不存在");
        }
        Knowledge update = new Knowledge();
        update.setId(id);
        update.setViewCount((exist.getViewCount() == null ? 0 : exist.getViewCount()) + 1);
        update.setLastViewTime(new Date());
        baseMapper.updateById(update);
        recordAction(exist, KnowledgeAction.ACTION_VIEW, 0);
        return ResponseDto.success(baseMapper.selectById(id));
    }

    @Override
    public ResponseDto<Knowledge> toggleFavorite(Long id) {
        Knowledge exist = requireExists(id);
        if (exist == null) {
            return ResponseDto.error("知识点不存在");
        }
        boolean toFavorite = exist.getStatus() == null || exist.getStatus() != STATUS_FAVORITE;
        Knowledge update = new Knowledge();
        update.setId(id);
        update.setStatus(toFavorite ? STATUS_FAVORITE : STATUS_NORMAL);
        baseMapper.updateById(update);
        recordAction(exist, toFavorite ? KnowledgeAction.ACTION_FAVORITE : KnowledgeAction.ACTION_UNFAVORITE, 0);
        return ResponseDto.success(baseMapper.selectById(id));
    }

    @Override
    public ResponseDto<Knowledge> ignore(Long id) {
        Knowledge exist = requireNotDeleted(id);
        if (exist == null) {
            return ResponseDto.error("知识点不存在");
        }
        Knowledge update = new Knowledge();
        update.setId(id);
        update.setDelFlag(DELETED);
        baseMapper.updateById(update);
        recordAction(exist, KnowledgeAction.ACTION_MASTER, 0);
        return ResponseDto.success(null);
    }

    @Override
    public ResponseDto<Knowledge> unignore(Long id) {
        Knowledge exist = requireDeleted(id);
        if (exist == null) {
            return ResponseDto.error("该题未标记为已掌握");
        }
        Knowledge update = new Knowledge();
        update.setId(id);
        update.setDelFlag(NOT_DELETED);
        baseMapper.updateById(update);
        recordAction(exist, KnowledgeAction.ACTION_UNMASTER, 0);
        return ResponseDto.success(baseMapper.selectById(id));
    }

    @Override
    public ResponseDto<KnowledgeNote> addNote(Long knowledgeId, String content) {
        if (!StringUtils.hasText(content)) {
            return ResponseDto.error("笔记内容不能为空");
        }
        Knowledge exist = requireExists(knowledgeId);
        if (exist == null) {
            return ResponseDto.error("知识点不存在");
        }
        KnowledgeNote note = new KnowledgeNote();
        note.setKnowledgeId(knowledgeId);
        note.setContent(content.trim());
        note.setImportant(0);
        note.setCreateTime(new Date());
        knowledgeNoteMapper.insert(note);
        recordAction(exist, KnowledgeAction.ACTION_NOTE, 0);
        return ResponseDto.success(note);
    }

    @Override
    public ResponseDto<KnowledgeNote> updateNote(Long noteId, KnowledgeNote note) {
        KnowledgeNote exist = knowledgeNoteMapper.selectById(noteId);
        if (exist == null) {
            return ResponseDto.error("笔记不存在");
        }
        KnowledgeNote update = new KnowledgeNote();
        update.setId(noteId);
        if (note != null && note.getContent() != null) {
            if (!StringUtils.hasText(note.getContent())) {
                return ResponseDto.error("笔记内容不能为空");
            }
            update.setContent(note.getContent().trim());
        }
        if (note != null && note.getImportant() != null) {
            update.setImportant(note.getImportant() == 1 ? 1 : 0);
        }
        knowledgeNoteMapper.updateById(update);
        return ResponseDto.success(knowledgeNoteMapper.selectById(noteId));
    }

    @Override
    public ResponseDto<KnowledgeNote> deleteNote(Long noteId) {
        KnowledgeNote exist = knowledgeNoteMapper.selectById(noteId);
        if (exist == null) {
            return ResponseDto.error("笔记不存在");
        }
        knowledgeNoteMapper.deleteById(noteId);
        return ResponseDto.success(null);
    }

    @Override
    public ResponseDto<KnowledgeNote> listNotes(Long knowledgeId) {
        List<KnowledgeNote> notes = knowledgeNoteMapper.selectList(new LambdaQueryWrapper<KnowledgeNote>()
                .eq(KnowledgeNote::getKnowledgeId, knowledgeId)
                .orderByDesc(KnowledgeNote::getImportant)
                .orderByDesc(KnowledgeNote::getCreateTime));
        return ResponseDto.success(notes);
    }

    @Override
    public ResponseDto<KnowledgeTagStat> tagStats(String mastered, String type) {
        QueryWrapper<Knowledge> wrapper = new QueryWrapper<>();
        wrapper.select(
                        "tag",
                        "count(*) as total",
                        "sum(case when view_count > 0 then 1 else 0 end) as learned");
        applyTagStatFilters(wrapper, mastered, type);
        wrapper.groupBy("tag");
        List<KnowledgeTagStat> stats = baseMapper.selectMaps(wrapper).stream().map(row -> {
            KnowledgeTagStat stat = new KnowledgeTagStat();
            stat.setTag(toInt(row.get("tag"), 0));
            stat.setTotal(toInt(row.get("total"), 0));
            stat.setLearned(toInt(row.get("learned"), 0));
            return stat;
        }).collect(Collectors.toList());
        return ResponseDto.success(stats);
    }

    /** 标签统计过滤条件：mastered/type 口径与刷题查询（requireByType/appendTypeCondition）保持一致 */
    private void applyTagStatFilters(QueryWrapper<Knowledge> wrapper, String mastered, String type) {
        if (MASTERED_FILTER.equals(mastered)) {
            wrapper.eq("del_flag", DELETED);
        } else if (!ALL_FILTER.equals(mastered)) {
            wrapper.eq("del_flag", NOT_DELETED);
        }
        if (FAVORITE_TYPE.equals(type)) {
            wrapper.eq("status", COLLECT_STATUS);
        } else if (NOTE_TYPE.equals(type)) {
            wrapper.inSql("id", "select distinct knowledge_id from t_knowledge_note");
        } else if (IMPORTANT_NOTE_TYPE.equals(type)) {
            wrapper.inSql("id", "select distinct knowledge_id from t_knowledge_note where important = 1");
        } else if (TODAY_TYPE.equals(type)) {
            Date[] range = todayRange();
            List<Long> ids = distinctKnowledgeIds(range[0], range[1], KnowledgeAction.ACTION_VIEW);
            wrapper.in("id", ids.isEmpty() ? Collections.singletonList(-1L) : ids);
        }
    }

    /** selectMaps 返回的聚合列可能是 String/Number，统一转 int */
    private int toInt(Object value, int defaultValue) {
        if (value == null) return defaultValue;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** 插入一条行为记录（异步无关紧要的统计埋点，失败不影响主流程） */
    private void recordAction(Knowledge knowledge, String action, int duration) {
        if (knowledge == null || knowledge.getId() == null) return;
        try {
            KnowledgeAction record = new KnowledgeAction();
            record.setKnowledgeId(knowledge.getId());
            record.setAction(action);
            record.setTag(knowledge.getTag());
            record.setDuration(Math.max(0, duration));
            record.setCreateTime(new Date());
            knowledgeActionMapper.insert(record);
        } catch (Exception ignored) {
            // 统计埋点失败不影响业务
        }
    }

    @Override
    public ResponseDto<Void> recordViewDuration(Long id, Integer duration) {
        if (id == null || duration == null || duration <= 0) {
            return ResponseDto.success(null);
        }
        Knowledge exist = baseMapper.selectById(id);
        if (exist == null) {
            return ResponseDto.success(null);
        }
        // 限制单次最长 30 分钟，避免前端异常导致的脏数据
        int safe = Math.min(duration, 30 * 60);
        recordAction(exist, KnowledgeAction.ACTION_VIEW, safe);
        return ResponseDto.success(null);
    }

    @Override
    public ResponseDto<KnowledgeDailyStat> dailyStats() {
        // 近 7 天（含今天）
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        cal.add(Calendar.DAY_OF_MONTH, -6);
        Date startDate = cal.getTime();

        // 先初始化 7 天全 0，保证没有行为的日期也能出现在结果里
        java.text.SimpleDateFormat dayFmt = new java.text.SimpleDateFormat("yyyy-MM-dd");
        Map<String, KnowledgeDailyStat> byDay = new java.util.LinkedHashMap<>();
        Calendar c = (Calendar) cal.clone();
        for (int i = 0; i < 7; i++) {
            KnowledgeDailyStat s = new KnowledgeDailyStat();
            s.setDate(c.getTime());
            s.setCount(0);
            s.setFavorite(0);
            s.setNote(0);
            s.setMastered(0);
            s.setDuration(0);
            byDay.put(dayFmt.format(c.getTime()), s);
            c.add(Calendar.DAY_OF_MONTH, 1);
        }

        // 学习数/时长/收藏数/掌握净值 来自行为表
        QueryWrapper<KnowledgeAction> wrapper = new QueryWrapper<>();
        wrapper.select(
                        "DATE(create_time) as day",
                        "count(distinct case when action = 'view' and duration >= 5 then knowledge_id end) as viewCount",
                        FAVORITE_COUNT_SQL,
                        "sum(case when action = 'master' then 1 when action = 'unmaster' then -1 else 0 end) as masterCount",
                        "sum(case when action = 'view' and duration >= 5 then duration else 0 end) as durationSec")
                .ge("create_time", startDate)
                .groupBy("DATE(create_time)")
                .orderByAsc("DATE(create_time)");
        for (Map<String, Object> row : knowledgeActionMapper.selectMaps(wrapper)) {
            KnowledgeDailyStat stat = byDay.get(dayKey(row.get("day")));
            if (stat == null) continue;
            stat.setCount(toInt(getIgnoreCase(row, "viewCount"), 0));
            stat.setFavorite(Math.max(0, toInt(getIgnoreCase(row, "favoriteCount"), 0)));
            stat.setMastered(Math.max(0, toInt(getIgnoreCase(row, "masterCount"), 0)));
            stat.setDuration(toInt(getIgnoreCase(row, "durationSec"), 0));
        }

        // 笔记数 来自笔记表（删除后数量会同步减少）
        QueryWrapper<KnowledgeNote> noteWrapper = new QueryWrapper<>();
        noteWrapper.select("DATE(create_time) as day", "count(*) as noteCount")
                .ge("create_time", startDate)
                .groupBy("DATE(create_time)");
        for (Map<String, Object> row : knowledgeNoteMapper.selectMaps(noteWrapper)) {
            KnowledgeDailyStat stat = byDay.get(dayKey(row.get("day")));
            if (stat != null) stat.setNote(toInt(getIgnoreCase(row, "noteCount"), 0));
        }

        return ResponseDto.success(new ArrayList<>(byDay.values()));
    }

    /** 把 DATE() 聚合结果统一格式化为 yyyy-MM-dd */
    private String dayKey(Object day) {
        if (day == null) return null;
        try {
            if (day instanceof java.sql.Date) return new java.text.SimpleDateFormat("yyyy-MM-dd").format((java.sql.Date) day);
            if (day instanceof java.util.Date) return new java.text.SimpleDateFormat("yyyy-MM-dd").format((java.util.Date) day);
            return day.toString().substring(0, 10);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public ResponseDto<KnowledgeDailyStat> dailyStatByDate(String date) {
        Date[] range = dayRange(date);
        if (range == null) {
            return ResponseDto.error("日期格式不正确，应为 yyyy-MM-dd");
        }
        return ResponseDto.success(statOfRange(date, range[0], range[1]));
    }

    /** 聚合 [start, end) 区间内的学习统计，date 仅用于回填 */
    private KnowledgeDailyStat statOfRange(String date, Date start, Date end) {
        QueryWrapper<KnowledgeAction> wrapper = new QueryWrapper<>();
        wrapper.select(
                        "count(distinct case when action = 'view' and duration >= 5 then knowledge_id end) as viewCount",
                        FAVORITE_COUNT_SQL,
                        "sum(case when action = 'master' then 1 when action = 'unmaster' then -1 else 0 end) as masterCount",
                        "sum(case when action = 'view' and duration >= 5 then duration else 0 end) as durationSec")
                .ge("create_time", start)
                .lt("create_time", end);
        List<Map<String, Object>> rows = knowledgeActionMapper.selectMaps(wrapper);

        KnowledgeDailyStat stat = new KnowledgeDailyStat();
        try {
            stat.setDate(new java.text.SimpleDateFormat("yyyy-MM-dd").parse(date));
        } catch (Exception ignored) {}
        stat.setCount(0);
        stat.setFavorite(0);
        stat.setNote(0);
        stat.setMastered(0);
        stat.setDuration(0);
        if (rows != null && !rows.isEmpty()) {
            Map<String, Object> row = rows.get(0);
            stat.setCount(toInt(getIgnoreCase(row, "viewCount"), 0));
            stat.setFavorite(Math.max(0, toInt(getIgnoreCase(row, "favoriteCount"), 0)));
            stat.setMastered(Math.max(0, toInt(getIgnoreCase(row, "masterCount"), 0)));
            stat.setDuration(toInt(getIgnoreCase(row, "durationSec"), 0));
        }
        // 笔记数来自笔记表，删除后同步减少
        QueryWrapper<KnowledgeNote> noteWrapper = new QueryWrapper<>();
        noteWrapper.ge("create_time", start).lt("create_time", end);
        stat.setNote(toInt(knowledgeNoteMapper.selectCount(noteWrapper), 0));
        return stat;
    }

    @Override
    public ResponseDto<com.curry.model.KnowledgeStatsOverview> statsOverview(String date) {
        if (!StringUtils.hasText(date) || dayRange(date) == null) {
            date = java.time.LocalDate.now().toString();
        }
        Date[] range = dayRange(date);
        Date[] prevRange = dayRange(java.time.LocalDate.parse(date).minusDays(1).toString());

        com.curry.model.KnowledgeStatsOverview overview = new com.curry.model.KnowledgeStatsOverview();
        overview.setDaily(dailyStats().getDataList());
        overview.setTag(tagDetailStats().getDataList());
        KnowledgeQuestionTopStat top = new KnowledgeQuestionTopStat();
        top.setNoteTop(topByNote());
        top.setDurationTop(topByDuration());
        top.setViewTop(topByView());
        overview.setTop(top);
        overview.setDayDurationTop(topDurationByDay());
        overview.setDay(statOfRange(date, range[0], range[1]));
        overview.setPrevDay(statOfRange(date, prevRange[0], prevRange[1]));
        return ResponseDto.success(overview);
    }

    @Override
    public ResponseDto<Knowledge> dailyQuestions(String date, String type) {
        Date[] range = dayRange(date);
        if (range == null) {
            return ResponseDto.error("日期格式不正确，应为 yyyy-MM-dd");
        }
        if (KnowledgeAction.ACTION_NOTE.equals(type)) {
            return ResponseDto.success(dailyNotedQuestions(range[0], range[1]));
        }
        List<Long> ids = distinctKnowledgeIds(range[0], range[1], type);
        if (ids.isEmpty()) {
            return ResponseDto.success(new ArrayList<>());
        }
        LambdaQueryWrapper<Knowledge> qw = new LambdaQueryWrapper<>();
        qw.in(Knowledge::getId, ids).orderByAsc(Knowledge::getId);
        // 已掌握列表只保留当前仍为掌握状态的题（取消掌握后同步移出，与掌握数净值一致）
        if (KnowledgeAction.ACTION_MASTER.equals(type)) {
            qw.eq(Knowledge::getDelFlag, DELETED);
        }
        List<Knowledge> list = baseMapper.selectList(qw);
        attachNotes(list);
        return ResponseDto.success(list);
    }

    /** 某日有笔记的题目列表，notes 只挂当日笔记 */
    private List<Knowledge> dailyNotedQuestions(Date start, Date end) {
        LambdaQueryWrapper<KnowledgeNote> noteWrapper = new LambdaQueryWrapper<>();
        noteWrapper.select(KnowledgeNote::getKnowledgeId, KnowledgeNote::getContent,
                        KnowledgeNote::getImportant, KnowledgeNote::getCreateTime, KnowledgeNote::getId)
                .ge(KnowledgeNote::getCreateTime, start)
                .lt(KnowledgeNote::getCreateTime, end)
                .orderByDesc(KnowledgeNote::getCreateTime);
        List<KnowledgeNote> notes = knowledgeNoteMapper.selectList(noteWrapper);
        if (notes.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, List<KnowledgeNote>> grouped = notes.stream()
                .collect(Collectors.groupingBy(KnowledgeNote::getKnowledgeId));
        LambdaQueryWrapper<Knowledge> qw = new LambdaQueryWrapper<>();
        qw.in(Knowledge::getId, new ArrayList<>(grouped.keySet())).orderByAsc(Knowledge::getId);
        List<Knowledge> list = baseMapper.selectList(qw);
        list.forEach(k -> k.setNotes(grouped.getOrDefault(k.getId(), Collections.emptyList())));
        return list;
    }

    @Override
    public ResponseDto<KnowledgeQuestionTopItem> dailyDurationByQuestion(String date) {
        Date[] range = dayRange(date);
        if (range == null) {
            return ResponseDto.error("日期格式不正确，应为 yyyy-MM-dd");
        }
        List<Map<String, Object>> rows = knowledgeActionMapper.durationByKnowledgeInRange(range[0], range[1]);
        return ResponseDto.success(buildTopItems(rows, "kid", "sec"));
    }

    @Override
    public ResponseDto<Knowledge> dailyRandomPractice(String date) {
        Date[] range = dayRange(date);
        if (range == null) {
            return ResponseDto.error("日期格式不正确，应为 yyyy-MM-dd");
        }
        List<Long> ids = distinctKnowledgeIds(range[0], range[1], KnowledgeAction.ACTION_VIEW);
        if (ids.size() <= 5) {
            return ResponseDto.success(new ArrayList<>());
        }
        LambdaQueryWrapper<Knowledge> qw = new LambdaQueryWrapper<>();
        qw.in(Knowledge::getId, ids).last("ORDER BY RAND() LIMIT 5");
        List<Knowledge> list = baseMapper.selectList(qw);
        attachNotes(list);
        return ResponseDto.success(list);
    }

    /** 解析 yyyy-MM-dd 为当日 [start, end) 区间；失败返回 null */
    private Date[] dayRange(String date) {
        if (!StringUtils.hasText(date)) return null;
        try {
            java.time.LocalDate d = java.time.LocalDate.parse(date);
            Date start = Date.from(d.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
            Date end = Date.from(d.plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
            return new Date[]{start, end};
        } catch (Exception e) {
            return null;
        }
    }

    /** 查询指定时间范围内某类行为（view/favorite/master）对应的去重 knowledge_id 集合 */
    private List<Long> distinctKnowledgeIds(Date start, Date end, String type) {
        QueryWrapper<KnowledgeAction> wrapper = new QueryWrapper<>();
        wrapper.select("distinct knowledge_id as kid")
                .ge("create_time", start)
                .lt("create_time", end);
        if (KnowledgeAction.ACTION_VIEW.equals(type)) {
            wrapper.eq("action", KnowledgeAction.ACTION_VIEW).ge("duration", 5);
        } else if (KnowledgeAction.ACTION_FAVORITE.equals(type)) {
            wrapper.eq("action", KnowledgeAction.ACTION_FAVORITE);
        } else if (KnowledgeAction.ACTION_MASTER.equals(type)) {
            wrapper.eq("action", KnowledgeAction.ACTION_MASTER);
        } else {
            return new ArrayList<>();
        }
        List<Map<String, Object>> rows = knowledgeActionMapper.selectMaps(wrapper);
        return rows.stream()
                .map(r -> toLong(getIgnoreCase(r, "kid")))
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
    }

    /** 给题目列表批量挂载笔记（按 knowledge_id 分组） */
    private void attachNotes(List<Knowledge> list) {
        if (list == null || list.isEmpty()) return;
        List<Long> ids = list.stream().map(Knowledge::getId).collect(Collectors.toList());
        LambdaQueryWrapper<KnowledgeNote> noteWrapper = new LambdaQueryWrapper<>();
        noteWrapper.in(KnowledgeNote::getKnowledgeId, ids).orderByDesc(KnowledgeNote::getCreateTime);
        List<KnowledgeNote> notes = knowledgeNoteMapper.selectList(noteWrapper);
        Map<Long, List<KnowledgeNote>> grouped = notes.stream()
                .collect(Collectors.groupingBy(KnowledgeNote::getKnowledgeId));
        list.forEach(k -> k.setNotes(grouped.getOrDefault(k.getId(), Collections.emptyList())));
    }

    @Override
    public ResponseDto<KnowledgeTagDetailStat> tagDetailStats() {
        Map<Integer, KnowledgeTagDetailStat> map = new HashMap<>();

        // 题目数 / 当前收藏数 / 已掌握数（按 t_knowledge 当前状态）
        QueryWrapper<Knowledge> kWrapper = new QueryWrapper<>();
        kWrapper.select(
                        "tag",
                        "sum(case when del_flag = 0 then 1 else 0 end) as total",
                        "sum(case when del_flag = 0 and status = 2 then 1 else 0 end) as favorite",
                        "sum(case when del_flag = 1 then 1 else 0 end) as mastered")
                .groupBy("tag");
        for (Map<String, Object> row : baseMapper.selectMaps(kWrapper)) {
            Integer tag = toInt(row.get("tag"), 0);
            KnowledgeTagDetailStat stat = map.computeIfAbsent(tag, t -> {
                KnowledgeTagDetailStat s = new KnowledgeTagDetailStat();
                s.setTag(t);
                s.setCount(0);
                s.setDuration(0);
                s.setFavorite(0);
                s.setNote(0);
                s.setMastered(0);
                return s;
            });
            stat.setCount(toInt(row.get("total"), 0));
            stat.setFavorite(toInt(row.get("favorite"), 0));
            stat.setMastered(toInt(row.get("mastered"), 0));
        }

        // 笔记数：当前存在的笔记条数（join t_knowledge 取 tag），实时统计能反映历史数据
        List<Map<String, Object>> noteRows = knowledgeNoteMapper.countByTag();
        for (Map<String, Object> row : noteRows) {
            Integer tag = toInt(row.get("tag"), 0);
            map.computeIfAbsent(tag, t -> {
                KnowledgeTagDetailStat s = new KnowledgeTagDetailStat();
                s.setTag(t);
                s.setCount(0);
                s.setDuration(0);
                s.setFavorite(0);
                s.setNote(0);
                s.setMastered(0);
                return s;
            }).setNote(toInt(row.get("noteCount"), 0));
        }

        // 耗时：从 t_knowledge_action 中 view 且 duration>=5 的有效刷题按 tag 汇总
        QueryWrapper<KnowledgeAction> aWrapper = new QueryWrapper<>();
        aWrapper.select("tag", "sum(duration) as durationSec")
                .eq("action", KnowledgeAction.ACTION_VIEW)
                .ge("duration", 5)
                .groupBy("tag");
        for (Map<String, Object> row : knowledgeActionMapper.selectMaps(aWrapper)) {
            Integer tag = toInt(row.get("tag"), 0);
            map.computeIfAbsent(tag, t -> {
                KnowledgeTagDetailStat s = new KnowledgeTagDetailStat();
                s.setTag(t);
                s.setCount(0);
                s.setDuration(0);
                s.setFavorite(0);
                s.setNote(0);
                s.setMastered(0);
                return s;
            }).setDuration(toInt(row.get("durationSec"), 0));
        }

        List<KnowledgeTagDetailStat> list = new ArrayList<>(map.values());
        list.sort((a, b) -> Integer.compare(a.getTag() == null ? 0 : a.getTag(), b.getTag() == null ? 0 : b.getTag()));
        return ResponseDto.success(list);
    }

    @Override
    public ResponseDto<KnowledgeQuestionTopStat> questionTopStats() {
        KnowledgeQuestionTopStat stat = new KnowledgeQuestionTopStat();
        stat.setNoteTop(topByNote());
        stat.setDurationTop(topByDuration());
        stat.setViewTop(topByView());
        return ResponseDto.success(stat);
    }

    /** 笔记数 TOP10（来自 t_knowledge_note 关联题干） */
    private List<KnowledgeQuestionTopItem> topByNote() {
        List<Map<String, Object>> rows = knowledgeNoteMapper.topByKnowledge();
        return buildTopItems(rows, "kid", "cnt");
    }

    /** 耗时 TOP10（秒） */
    private List<KnowledgeQuestionTopItem> topByDuration() {
        List<Map<String, Object>> rows = knowledgeActionMapper.topDurationByKnowledge();
        return buildTopItems(rows, "kid", "sec");
    }

    /** 查看次数 TOP10：按 action 表统计有效刷题次数（action='view' 且 duration>=5） */
    private List<KnowledgeQuestionTopItem> topByView() {
        List<Map<String, Object>> rows = knowledgeActionMapper.topViewCountByKnowledge();
        return buildTopItems(rows, "kid", "cnt");
    }

    /** 单日耗时 TOP10（秒，按日期） */
    private List<KnowledgeDayDurationTopItem> topDurationByDay() {
        List<KnowledgeDayDurationTopItem> items = new ArrayList<>();
        for (Map<String, Object> row : knowledgeActionMapper.topDurationByDay()) {
            String day = dayKey(getIgnoreCase(row, "day"));
            if (day == null) continue;
            KnowledgeDayDurationTopItem item = new KnowledgeDayDurationTopItem();
            item.setDate(day);
            item.setValue(toInt(getIgnoreCase(row, "sec"), 0));
            items.add(item);
        }
        return items;
    }

    /** 把 group 聚合结果（kid/cnt）拼成带题干与数值的列表 */
    private List<KnowledgeQuestionTopItem> buildTopItems(List<Map<String, Object>> rows, String idKey, String valueKey) {
        List<KnowledgeQuestionTopItem> items = new ArrayList<>();
        if (rows == null || rows.isEmpty()) return items;
        List<Long> ids = rows.stream()
                .map(r -> toLong(getIgnoreCase(r, idKey)))
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
        Map<Long, String> questionMap = new HashMap<>();
        if (!ids.isEmpty()) {
            LambdaQueryWrapper<Knowledge> qw = new LambdaQueryWrapper<>();
            qw.select(Knowledge::getId, Knowledge::getQuestion).in(Knowledge::getId, ids);
            for (Knowledge k : baseMapper.selectList(qw)) {
                questionMap.put(k.getId(), k.getQuestion());
            }
        }
        for (Map<String, Object> row : rows) {
            Long kid = toLong(getIgnoreCase(row, idKey));
            if (kid == null) continue;
            KnowledgeQuestionTopItem item = new KnowledgeQuestionTopItem();
            item.setId(kid);
            item.setQuestion(questionMap.getOrDefault(kid, ""));
            item.setValue(toInt(getIgnoreCase(row, valueKey), 0));
            items.add(item);
        }
        return items;
    }

    /** Map 取值不区分大小写（应对 MyBatis selectMaps 在不同 JDBC 下大小写不一致的问题） */
    private Object getIgnoreCase(Map<String, Object> row, String key) {
        if (row == null || key == null) return null;
        if (row.containsKey(key)) return row.get(key);
        for (Map.Entry<String, Object> e : row.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    private Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 查询 id 大于 cursor（tag 非空时同标签）且符合 type/mastered 筛选的第一条知识点 */
    private Knowledge selectNextAfter(Long cursor, Integer tag, String type, String mastered) {
        LambdaQueryWrapper<Knowledge> wrapper = baseQueryWrapper(type, mastered)
                .gt(Knowledge::getId, cursor);
        if (tag != null) {
            wrapper.eq(Knowledge::getTag, tag);
        }
        appendTypeCondition(wrapper, type);
        return baseMapper.selectOne(wrapper.orderByAsc(Knowledge::getId).last("LIMIT 1"));
    }

    /** 查询 id 小于 cursor（tag 非空时同标签）且符合 type/mastered 筛选的第一条知识点（按 id 倒序） */
    private Knowledge selectPrevBefore(Long cursor, Integer tag, String type, String mastered) {
        LambdaQueryWrapper<Knowledge> wrapper = baseQueryWrapper(type, mastered)
                .lt(Knowledge::getId, cursor);
        if (tag != null) {
            wrapper.eq(Knowledge::getTag, tag);
        }
        appendTypeCondition(wrapper, type);
        return baseMapper.selectOne(wrapper.orderByDesc(Knowledge::getId).last("LIMIT 1"));
    }

    /** 基础过滤：mastered 决定掌握状态（mastered-已掌握 / all-全部 / 空-未掌握） */
    private LambdaQueryWrapper<Knowledge> baseQueryWrapper(String type, String mastered) {
        LambdaQueryWrapper<Knowledge> wrapper = new LambdaQueryWrapper<>();
        if (!ALL_FILTER.equals(mastered)) {
            wrapper.eq(Knowledge::getDelFlag, MASTERED_FILTER.equals(mastered) ? DELETED : NOT_DELETED);
        }
        return wrapper;
    }

    private void appendTypeCondition(LambdaQueryWrapper<Knowledge> wrapper, String type) {
        if (FAVORITE_TYPE.equals(type)) {
            wrapper.eq(Knowledge::getStatus, COLLECT_STATUS);
        }
        if (NOTE_TYPE.equals(type) || IMPORTANT_NOTE_TYPE.equals(type)) {
            LambdaQueryWrapper<KnowledgeNote> noteWrapper = new LambdaQueryWrapper<KnowledgeNote>()
                    .select(KnowledgeNote::getKnowledgeId);
            if (IMPORTANT_NOTE_TYPE.equals(type)) {
                noteWrapper.eq(KnowledgeNote::getImportant, 1);
            }
            List<KnowledgeNote> knowledgeNoteList = knowledgeNoteMapper.selectList(noteWrapper);
            if (CollectionUtils.isNotEmpty(knowledgeNoteList)) {
                List<Long> idList = knowledgeNoteList.stream().map(KnowledgeNote::getKnowledgeId)
                        .distinct().collect(Collectors.toList());
                wrapper.in(Knowledge::getId, idList);
            }
        }
        if (TODAY_TYPE.equals(type)) {
            Date[] range = todayRange();
            List<Long> ids = distinctKnowledgeIds(range[0], range[1], KnowledgeAction.ACTION_VIEW);
            // 今日无有效刷题记录时用不存在的 id 兜底，保证查不到任何题
            wrapper.in(Knowledge::getId, ids.isEmpty() ? Collections.singletonList(-1L) : ids);
        }
    }

    /** 计算题目在当前筛选范围内的序号与总数，写入瞬态字段 index/total */
    private void fillPosition(Knowledge knowledge, Integer tag, String type, String mastered) {
        if (knowledge == null || knowledge.getId() == null) {
            return;
        }
        LambdaQueryWrapper<Knowledge> wrapper = baseQueryWrapper(type, mastered);
        if (tag != null) {
            wrapper.eq(Knowledge::getTag, tag);
        }
        appendTypeCondition(wrapper, type);
        Long total = baseMapper.selectCount(wrapper);
        LambdaQueryWrapper<Knowledge> indexWrapper = baseQueryWrapper(type, mastered)
                .le(Knowledge::getId, knowledge.getId());
        if (tag != null) {
            indexWrapper.eq(Knowledge::getTag, tag);
        }
        appendTypeCondition(indexWrapper, type);
        Long index = baseMapper.selectCount(indexWrapper);
        knowledge.setIndex(total == 0 ? 0 : index.intValue());
        knowledge.setTotal(total.intValue());
    }

    /** 按 id 取题并校验掌握状态与当前筛选一致（mastered-已掌握 / all-全部 / 空-未掌握） */
    private Knowledge requireByType(Long id, String mastered) {
        if (id == null) {
            return null;
        }
        Knowledge knowledge = baseMapper.selectById(id);
        if (knowledge == null) {
            return null;
        }
        Integer delFlag = knowledge.getDelFlag();
        boolean deleted = delFlag != null && delFlag == DELETED;
        if (MASTERED_FILTER.equals(mastered)) {
            return deleted ? knowledge : null;
        }
        if (ALL_FILTER.equals(mastered)) {
            return knowledge;
        }
        return deleted ? null : knowledge;
    }

    /** 今天 [start, end) 区间，用于"今日已刷题"筛选 */
    private Date[] todayRange() {
        java.time.LocalDate d = java.time.LocalDate.now();
        Date start = Date.from(d.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
        Date end = Date.from(d.plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());
        return new Date[]{start, end};
    }

    private Knowledge requireNotDeleted(Long id) {
        if (id == null) {
            return null;
        }
        Knowledge knowledge = baseMapper.selectById(id);
        if (knowledge == null || (knowledge.getDelFlag() != null && knowledge.getDelFlag() == DELETED)) {
            return null;
        }
        return knowledge;
    }

    private Knowledge requireDeleted(Long id) {
        if (id == null) {
            return null;
        }
        Knowledge knowledge = baseMapper.selectById(id);
        if (knowledge == null || knowledge.getDelFlag() == null || knowledge.getDelFlag() != DELETED) {
            return null;
        }
        return knowledge;
    }

    /** 按 id 取题，不校验掌握状态（已掌握的题同样可以收藏、记笔记） */
    private Knowledge requireExists(Long id) {
        return id == null ? null : baseMapper.selectById(id);
    }
}
