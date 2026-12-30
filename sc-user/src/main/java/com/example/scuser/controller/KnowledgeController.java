package com.example.scuser.controller;

import com.curry.model.Knowledge;
import com.curry.model.KnowledgeDailyStat;
import com.curry.model.KnowledgeNote;
import com.curry.model.KnowledgeQuestionTopStat;
import com.curry.model.KnowledgeTagDetailStat;
import com.curry.model.KnowledgeTagStat;
import com.example.scuser.service.KnowledgeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import response.ResponseDto;

@RestController
@RequestMapping("/user/knowledge")
public class KnowledgeController {

    @Autowired
    private KnowledgeService knowledgeService;

    @PostMapping
    public ResponseDto<Knowledge> add(@RequestBody Knowledge knowledge) {
        return knowledgeService.add(knowledge);
    }

    /** 更新知识点答案，仅修改 answer 字段 */
    @PutMapping("/{id}/answer")
    public ResponseDto<Knowledge> updateAnswer(@PathVariable("id") Long id,
                                               @RequestBody Knowledge knowledge) {
        return knowledgeService.updateAnswer(id, knowledge == null ? null : knowledge.getAnswer());
    }

    /** 按关键字搜索题干，用于输入自动补全；tag 为标签筛选；type/mastered 语义同 next */
    @GetMapping("/search")
    public ResponseDto<Knowledge> search(@RequestParam("keyword") String keyword,
                                         @RequestParam(value = "tag", required = false) Integer tag,
                                         @RequestParam(value = "type", required = false) String type,
                                         @RequestParam(value = "mastered", required = false) String mastered) {
        return knowledgeService.search(keyword, tag, type, mastered);
    }

    /** 按 id 取题，用于恢复上次浏览位置；mastered 为掌握状态（mastered-已掌握 / all-全部 / 空-未掌握） */
    @GetMapping("/{id}")
    public ResponseDto<Knowledge> get(@PathVariable("id") Long id,
                                      @RequestParam(value = "type", required = false) String type,
                                      @RequestParam(value = "mastered", required = false) String mastered) {
        return knowledgeService.getById(id, type, mastered);
    }

    /** 按标签取题目列表（含笔记），用于统计页下钻 */
    @GetMapping("/byTag")
    public ResponseDto<Knowledge> byTag(@RequestParam("tag") Integer tag,
                                        @RequestParam(value = "metric", required = false) String metric) {
        return knowledgeService.listByTag(tag, metric);
    }

    /** 浏览下一题，currentId 为当前题 id，首次传空；tag 为标签筛选；type 为范围（favorite/note/important-note/today），mastered 为掌握状态（mastered-已掌握 / all-全部 / 空-未掌握） */
    @GetMapping("/next")
    public ResponseDto<Knowledge> next(@RequestParam(value = "currentId", required = false) Long currentId,
                                       @RequestParam(value = "tag", required = false) Integer tag,
                                       @RequestParam(value = "type", required = false) String type,
                                       @RequestParam(value = "mastered", required = false) String mastered) {
        return knowledgeService.next(currentId, tag, type, mastered);
    }

    /** 浏览上一题，currentId 为当前题 id；type/mastered 语义同 next */
    @GetMapping("/prev")
    public ResponseDto<Knowledge> prev(@RequestParam(value = "currentId", required = false) Long currentId,
                                       @RequestParam(value = "tag", required = false) Integer tag,
                                       @RequestParam(value = "type", required = false) String type,
                                       @RequestParam(value = "mastered", required = false) String mastered) {
        return knowledgeService.prev(currentId, tag, type, mastered);
    }

    /** 随机浏览一题；tag/type/mastered 非空时按当前范围过滤 */
    @GetMapping("/random")
    public ResponseDto<Knowledge> random(@RequestParam(value = "tag", required = false) Integer tag,
                                         @RequestParam(value = "type", required = false) String type,
                                         @RequestParam(value = "mastered", required = false) String mastered) {
        return knowledgeService.random(tag, type, mastered);
    }

    /** 按题号（在当前筛选范围内的序号，从 1 开始）跳转；type/mastered 语义同 next */
    @GetMapping("/byIndex")
    public ResponseDto<Knowledge> byIndex(@RequestParam("index") Integer index,
                                          @RequestParam(value = "tag", required = false) Integer tag,
                                          @RequestParam(value = "type", required = false) String type,
                                          @RequestParam(value = "mastered", required = false) String mastered) {
        return knowledgeService.byIndex(index, tag, type, mastered);
    }

    /** 查看答案，同时记录查看进度 */
    @PostMapping("/view/{id}")
    public ResponseDto<Knowledge> view(@PathVariable("id") Long id) {
        return knowledgeService.view(id);
    }

    /** 切换收藏 */
    @PostMapping("/favorite/{id}")
    public ResponseDto<Knowledge> favorite(@PathVariable("id") Long id) {
        return knowledgeService.toggleFavorite(id);
    }

    /** 忽略试题（逻辑删除） */
    @PostMapping("/ignore/{id}")
    public ResponseDto<Knowledge> ignore(@PathVariable("id") Long id) {
        return knowledgeService.ignore(id);
    }

    /** 取消掌握（恢复已忽略的试题） */
    @PostMapping("/unignore/{id}")
    public ResponseDto<Knowledge> unignore(@PathVariable("id") Long id) {
        return knowledgeService.unignore(id);
    }

    @PostMapping("/{id}/note")
    public ResponseDto<KnowledgeNote> addNote(@PathVariable("id") Long id, @RequestBody KnowledgeNote note) {
        return knowledgeService.addNote(id, note == null ? null : note.getContent());
    }

    @PutMapping("/note/{noteId}")
    public ResponseDto<KnowledgeNote> updateNote(@PathVariable("noteId") Long noteId, @RequestBody KnowledgeNote note) {
        return knowledgeService.updateNote(noteId, note);
    }

    @DeleteMapping("/note/{noteId}")
    public ResponseDto<KnowledgeNote> deleteNote(@PathVariable("noteId") Long noteId) {
        return knowledgeService.deleteNote(noteId);
    }

    @GetMapping("/{id}/notes")
    public ResponseDto<KnowledgeNote> listNotes(@PathVariable("id") Long id) {
        return knowledgeService.listNotes(id);
    }

    /** 按标签统计知识点总数与已学习数，mastered/type 过滤口径与刷题查询一致，用于标签下拉框进度展示 */
    @GetMapping("/tagStats")
    public ResponseDto<KnowledgeTagStat> tagStats(
            @RequestParam(value = "mastered", required = false) String mastered,
            @RequestParam(value = "type", required = false) String type) {
        return knowledgeService.tagStats(mastered, type);
    }

    /** 时间维度：近七天每日刷题/收藏/笔记/掌握/耗时 */
    @GetMapping("/stats/daily")
    public ResponseDto<KnowledgeDailyStat> dailyStats() {
        return knowledgeService.dailyStats();
    }

    /** 单日统计：按指定日期（yyyy-MM-dd）查询刷题/收藏/笔记/掌握/耗时 */
    @GetMapping("/stats/daily/{date}")
    public ResponseDto<KnowledgeDailyStat> dailyStatByDate(@PathVariable("date") String date) {
        return knowledgeService.dailyStatByDate(date);
    }

    /** 学习统计页首屏聚合：近七天 + 标签 + TOP10 + 指定日 + 前一日 */
    @GetMapping("/stats/overview")
    public ResponseDto<com.curry.model.KnowledgeStatsOverview> statsOverview(
            @RequestParam(value = "date", required = false) String date) {
        return knowledgeService.statsOverview(date);
    }

    /** 某日某类型（view/favorite/mastered）对应的题目列表（含答案与笔记） */
    @GetMapping("/stats/daily/{date}/questions")
    public ResponseDto<Knowledge> dailyQuestions(@PathVariable("date") String date,
                                                 @RequestParam("type") String type) {
        return knowledgeService.dailyQuestions(date, type);
    }

    /** 某日刷题耗时按题目聚合（秒），用于玫瑰图 */
    @GetMapping("/stats/daily/{date}/durationByQuestion")
    public ResponseDto<com.curry.model.KnowledgeQuestionTopItem> dailyDurationByQuestion(@PathVariable("date") String date) {
        return knowledgeService.dailyDurationByQuestion(date);
    }

    /** 某日已刷题中随机取 5 道（含答案与笔记）；当日刷题数 ≤ 5 时返回空列表 */
    @GetMapping("/stats/daily/{date}/randomPractice")
    public ResponseDto<Knowledge> dailyRandomPractice(@PathVariable("date") String date) {
        return knowledgeService.dailyRandomPractice(date);
    }

    /** 标签维度：题目数/耗时/收藏/笔记/掌握 */
    @GetMapping("/stats/tag")
    public ResponseDto<KnowledgeTagDetailStat> tagDetailStats() {
        return knowledgeService.tagDetailStats();
    }

    /** 试题维度：笔记/耗时/查看 三个 TOP10 */
    @GetMapping("/stats/questionTop")
    public ResponseDto<KnowledgeQuestionTopStat> questionTopStats() {
        return knowledgeService.questionTopStats();
    }

    /** 上报一次刷题耗时（秒），支持 query 参数或 JSON body（页面卸载时 keepalive 兜底） */
    @PostMapping("/viewDuration/{id}")
    public ResponseDto<Void> recordViewDuration(@PathVariable("id") Long id,
                                                @RequestParam(value = "duration", required = false) Integer duration,
                                                @RequestBody(required = false) java.util.Map<String, Object> body) {
        Integer sec = duration;
        if (sec == null && body != null && body.get("duration") != null) {
            try {
                sec = Integer.parseInt(body.get("duration").toString());
            } catch (NumberFormatException ignored) {}
        }
        return knowledgeService.recordViewDuration(id, sec);
    }
}
