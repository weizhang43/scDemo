package com.example.scuser.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.curry.model.SportCheckin;
import com.curry.model.SportCheckinSetting;
import com.curry.model.SysDictData;
import com.example.scuser.mapper.SportCheckinMapper;
import com.example.scuser.mapper.SportCheckinSettingMapper;
import com.example.scuser.mapper.SysDictDataMapper;
import com.example.scuser.service.SportCheckinService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import response.ResponseDto;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class SportCheckinServiceImpl extends ServiceImpl<SportCheckinMapper, SportCheckin> implements SportCheckinService {

    private static final String DICT_TYPE_SPORT = "sport_type";
    private static final int STATUS_ENABLED = 1;
    private static final int STATUS_NORMAL = 1;
    private static final int STATUS_DELETED = 0;

    /** 补打卡最大回溯天数：允许补最近 3 天（含今天共 4 个可选日期），补卡可修复断签 */
    private static final int MAX_RETRO_DAYS = 3;

    /** true=模式A 一天多条；false=模式B 一天仅一条 */
    private static final boolean ALLOW_MULTIPLE_PER_DAY = false;

    /** 未自定义时的默认周目标（天） */
    private static final int DEFAULT_WEEK_GOAL_DAYS = 5;
    /** 未自定义时的默认月目标（天） */
    private static final int DEFAULT_MONTH_GOAL_DAYS = 20;

    /** 全局目标设置行固定主键 */
    private static final int SETTING_ROW_ID = 1;

    private static final ZoneId ZONE = ZoneId.of("GMT+8");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    @Autowired
    private SysDictDataMapper sysDictDataMapper;

    @Autowired
    private SportCheckinSettingMapper settingMapper;

    @Override
    @Transactional
    public ResponseDto<SportCheckin> addCheckin(SportCheckin checkin, Long userId) {
        if (checkin == null) {
            return ResponseDto.error("参数不能为空");
        }
        if (!StringUtils.hasText(checkin.getSportTypeCode())) {
            return ResponseDto.error("运动类型不能为空");
        }
        if (!isSportTypeEnabled(checkin.getSportTypeCode())) {
            return ResponseDto.error("运动类型无效或已停用");
        }
        if (checkin.getSportDuration() == null || checkin.getSportDuration() <= 0) {
            return ResponseDto.error("运动时长必须大于 0 分钟");
        }
        LocalDate checkinLocalDate = toLocalDate(checkin.getCheckinDate());
        if (checkinLocalDate == null) {
            checkinLocalDate = LocalDate.now(ZONE);
        }
        LocalDate today = LocalDate.now(ZONE);
        if (checkinLocalDate.isAfter(today)) {
            return ResponseDto.error("不能对未来日期打卡");
        }
        long daysBetween = ChronoUnit.DAYS.between(checkinLocalDate, today);
        if (daysBetween > MAX_RETRO_DAYS) {
            return ResponseDto.error(MAX_RETRO_DAYS == 0 ? "只能打卡当天" : "补打卡最多支持" + MAX_RETRO_DAYS + "天内的日期");
        }
        Long uid = userId == null ? 0L : userId;
        if (!ALLOW_MULTIPLE_PER_DAY) {
            Long cnt = baseMapper.selectCount(new LambdaQueryWrapper<SportCheckin>()
                    .eq(SportCheckin::getUserId, uid)
                    .eq(SportCheckin::getStatus, STATUS_NORMAL)
                    .eq(SportCheckin::getCheckinDate, toDate(checkinLocalDate)));
            if (cnt != null && cnt > 0) {
                return ResponseDto.error("今日已打卡，每天仅限一次");
            }
        }
        Date now = new Date();
        checkin.setId(null);
        checkin.setUserId(uid);
        checkin.setCheckinDate(toDate(checkinLocalDate));
        checkin.setSubmitTime(now);
        checkin.setStatus(STATUS_NORMAL);
        checkin.setCreateTime(now);
        checkin.setUpdateTime(now);
        baseMapper.insert(checkin);
        return ResponseDto.success(checkin);
    }

    @Override
    @Transactional
    public ResponseDto<SportCheckin> updateCheckin(SportCheckin checkin, Long userId) {
        if (checkin == null || checkin.getId() == null) {
            return ResponseDto.error("打卡ID不能为空");
        }
        SportCheckin exist = baseMapper.selectById(checkin.getId());
        if (exist == null || exist.getStatus() == null || exist.getStatus() != STATUS_NORMAL) {
            return ResponseDto.error("打卡记录不存在");
        }
        Long uid = userId == null ? 0L : userId;
        if (!uid.equals(exist.getUserId())) {
            return ResponseDto.error("无权限修改他人打卡");
        }
        if (StringUtils.hasText(checkin.getSportTypeCode())
                && !isSportTypeEnabled(checkin.getSportTypeCode())) {
            return ResponseDto.error("运动类型无效或已停用");
        }
        if (checkin.getSportDuration() != null && checkin.getSportDuration() <= 0) {
            return ResponseDto.error("运动时长必须大于 0 分钟");
        }
        if (checkin.getCheckinDate() != null) {
            LocalDate newDate = toLocalDate(checkin.getCheckinDate());
            LocalDate today = LocalDate.now(ZONE);
            if (newDate.isAfter(today)) {
                return ResponseDto.error("不能改为未来日期");
            }
            // 日期未变更时（编辑窗口外的旧记录）：跳过补卡窗口与占位校验，仅更新其余字段
            if (!newDate.equals(toLocalDate(exist.getCheckinDate()))) {
                if (ChronoUnit.DAYS.between(newDate, today) > MAX_RETRO_DAYS) {
                    return ResponseDto.error(MAX_RETRO_DAYS == 0 ? "打卡日期不可修改" : "日期超出补打卡范围");
                }
                if (!ALLOW_MULTIPLE_PER_DAY) {
                    Long cnt = baseMapper.selectCount(new LambdaQueryWrapper<SportCheckin>()
                            .eq(SportCheckin::getUserId, uid)
                            .eq(SportCheckin::getStatus, STATUS_NORMAL)
                            .eq(SportCheckin::getCheckinDate, toDate(newDate))
                            .ne(SportCheckin::getId, exist.getId()));
                    if (cnt != null && cnt > 0) {
                        return ResponseDto.error("目标日期已有打卡记录");
                    }
                }
            }
            exist.setCheckinDate(toDate(newDate));
        }
        if (StringUtils.hasText(checkin.getSportTypeCode())) {
            exist.setSportTypeCode(checkin.getSportTypeCode());
        }
        if (checkin.getSportDuration() != null) {
            exist.setSportDuration(checkin.getSportDuration());
        }
        if (checkin.getNote() != null) {
            exist.setNote(checkin.getNote());
        }
        exist.setUpdateTime(new Date());
        baseMapper.updateById(exist);
        return ResponseDto.success(baseMapper.selectById(exist.getId()));
    }

    @Override
    @Transactional
    public ResponseDto<SportCheckin> deleteCheckin(Long id, Long userId) {
        if (id == null) {
            return ResponseDto.error("打卡ID不能为空");
        }
        SportCheckin exist = baseMapper.selectById(id);
        if (exist == null || exist.getStatus() == null || exist.getStatus() != STATUS_NORMAL) {
            return ResponseDto.error("打卡记录不存在或已删除");
        }
        Long uid = userId == null ? 0L : userId;
        if (!uid.equals(exist.getUserId())) {
            return ResponseDto.error("无权限删除他人打卡");
        }
        exist.setStatus(STATUS_DELETED);
        exist.setUpdateTime(new Date());
        baseMapper.updateById(exist);
        return ResponseDto.success(null);
    }

    @Override
    public ResponseDto<SportCheckin> listCheckin(Long userId, String startDate, String endDate) {
        Long uid = userId == null ? 0L : userId;
        LambdaQueryWrapper<SportCheckin> wrapper = new LambdaQueryWrapper<SportCheckin>()
                .eq(SportCheckin::getUserId, uid)
                .eq(SportCheckin::getStatus, STATUS_NORMAL);
        if (StringUtils.hasText(startDate)) {
            Date d = parseDate(startDate);
            if (d != null) wrapper.ge(SportCheckin::getCheckinDate, d);
        }
        if (StringUtils.hasText(endDate)) {
            Date d = parseDate(endDate);
            if (d != null) wrapper.le(SportCheckin::getCheckinDate, d);
        }
        wrapper.orderByDesc(SportCheckin::getCheckinDate).orderByDesc(SportCheckin::getSubmitTime);
        List<SportCheckin> list = baseMapper.selectList(wrapper);
        return ResponseDto.success(list);
    }

    @Override
    public ResponseDto<List<String>> calendar(Long userId, String month) {
        Long uid = userId == null ? 0L : userId;
        LocalDate monthStart;
        try {
            monthStart = LocalDate.parse(month + "-01", DATE_FMT);
        } catch (Exception e) {
            monthStart = LocalDate.now(ZONE).withDayOfMonth(1);
        }
        LocalDate monthEnd = monthStart.plusMonths(1).minusDays(1);
        List<SportCheckin> list = baseMapper.selectList(new LambdaQueryWrapper<SportCheckin>()
                .eq(SportCheckin::getUserId, uid)
                .eq(SportCheckin::getStatus, STATUS_NORMAL)
                .ge(SportCheckin::getCheckinDate, toDate(monthStart))
                .le(SportCheckin::getCheckinDate, toDate(monthEnd)));
        Set<String> days = list.stream()
                .map(c -> toLocalDate(c.getCheckinDate()).format(DATE_FMT))
                .collect(Collectors.toSet());
        return ResponseDto.success((Object) new ArrayList<>(days));
    }

    @Override
    public ResponseDto<Map<String, Object>> stats(Long userId, String month) {
        Long uid = userId == null ? 0L : userId;
        List<SportCheckin> all = baseMapper.selectList(new LambdaQueryWrapper<SportCheckin>()
                .eq(SportCheckin::getUserId, uid)
                .eq(SportCheckin::getStatus, STATUS_NORMAL)
                .orderByDesc(SportCheckin::getCheckinDate));

        Set<LocalDate> distinctDates = all.stream()
                .map(c -> toLocalDate(c.getCheckinDate()))
                .collect(Collectors.toCollection(HashSet::new));

        int streakDays = computeStreak(distinctDates);

        LocalDate today = LocalDate.now(ZONE);
        LocalDate weekStart = today.with(java.time.DayOfWeek.MONDAY);
        // 指定月份时月统计锁定该月；否则统计当前自然月
        LocalDate parsedStart = null;
        if (StringUtils.hasText(month)) {
            try {
                parsedStart = LocalDate.parse(month + "-01", DATE_FMT);
            } catch (Exception e) {
                parsedStart = null;
            }
        }
        final LocalDate monthStart = parsedStart != null ? parsedStart : today.withDayOfMonth(1);
        final LocalDate monthEnd = parsedStart != null ? monthStart.plusMonths(1).minusDays(1) : today;

        long weekDays = distinctDates.stream()
                .filter(d -> !d.isBefore(weekStart) && !d.isAfter(today))
                .count();
        long monthDays = distinctDates.stream()
                .filter(d -> !d.isBefore(monthStart) && !d.isAfter(monthEnd))
                .count();
        long totalDuration = all.stream()
                .filter(c -> c.getSportDuration() != null)
                .filter(c -> {
                    LocalDate d = toLocalDate(c.getCheckinDate());
                    return !d.isBefore(monthStart) && !d.isAfter(monthEnd);
                })
                .mapToLong(SportCheckin::getSportDuration)
                .sum();

        Map<String, Object> result = new HashMap<>(8);
        result.put("streakDays", streakDays);
        result.put("weekDays", weekDays);
        result.put("monthDays", monthDays);
        result.put("totalDuration", totalDuration);
        result.put("totalCount", all.size());
        Map<String, Integer> goals = effectiveGoals();
        result.put("weekGoalDays", goals.get("weekGoalDays"));
        result.put("monthGoalDays", goals.get("monthGoalDays"));
        return ResponseDto.success(result);
    }

    @Override
    public ResponseDto<Map<String, Object>> getSetting() {
        Map<String, Object> result = new HashMap<>(8);
        result.putAll(effectiveGoals());
        result.put("retroDays", MAX_RETRO_DAYS);
        return ResponseDto.success((Object) result);
    }

    @Override
    @Transactional
    public ResponseDto<SportCheckinSetting> saveSetting(SportCheckinSetting setting) {
        if (setting == null) {
            return ResponseDto.error("参数不能为空");
        }
        int week = setting.getWeekGoalDays() == null ? DEFAULT_WEEK_GOAL_DAYS : setting.getWeekGoalDays();
        int month = setting.getMonthGoalDays() == null ? DEFAULT_MONTH_GOAL_DAYS : setting.getMonthGoalDays();
        if (week < 1 || week > 7) {
            return ResponseDto.error("周目标需在 1-7 天之间");
        }
        if (month < 1 || month > 31) {
            return ResponseDto.error("月目标需在 1-31 天之间");
        }
        Date now = new Date();
        SportCheckinSetting exist = settingMapper.selectById(SETTING_ROW_ID);
        if (exist == null) {
            exist = new SportCheckinSetting();
            exist.setId(SETTING_ROW_ID);
            exist.setWeekGoalDays(week);
            exist.setMonthGoalDays(month);
            exist.setCreateTime(now);
            exist.setUpdateTime(now);
            settingMapper.insert(exist);
        } else {
            exist.setWeekGoalDays(week);
            exist.setMonthGoalDays(month);
            exist.setUpdateTime(now);
            settingMapper.updateById(exist);
        }
        return ResponseDto.success(exist);
    }

    /** 生效目标：全局设置行（id=1）优先，未设置/表未建回落默认值 */
    private Map<String, Integer> effectiveGoals() {
        Integer week = DEFAULT_WEEK_GOAL_DAYS;
        Integer month = DEFAULT_MONTH_GOAL_DAYS;
        try {
            SportCheckinSetting s = settingMapper.selectById(SETTING_ROW_ID);
            if (s != null) {
                if (s.getWeekGoalDays() != null) {
                    week = s.getWeekGoalDays();
                }
                if (s.getMonthGoalDays() != null) {
                    month = s.getMonthGoalDays();
                }
            }
        } catch (Exception e) {
            // t_sport_checkin_setting 未执行建表 SQL 时会走到这里：静默回落默认目标
        }
        Map<String, Integer> goals = new HashMap<>(4);
        goals.put("weekGoalDays", week);
        goals.put("monthGoalDays", month);
        return goals;
    }

    @Override
    public ResponseDto<List<Map<String, Object>>> typeList() {
        List<SysDictData> list = sysDictDataMapper.selectList(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, DICT_TYPE_SPORT)
                .eq(SysDictData::getStatus, STATUS_ENABLED)
                .orderByAsc(SysDictData::getSortOrder));
        List<Map<String, Object>> result = list.stream().map(d -> {
            Map<String, Object> m = new HashMap<>(4);
            m.put("code", d.getDictValue());
            m.put("name", d.getDictLabel());
            m.put("sort", d.getSortOrder());
            return m;
        }).collect(Collectors.toList());
        return ResponseDto.success((Object) result);
    }

    private boolean isSportTypeEnabled(String code) {
        Long cnt = sysDictDataMapper.selectCount(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, DICT_TYPE_SPORT)
                .eq(SysDictData::getDictValue, code)
                .eq(SysDictData::getStatus, STATUS_ENABLED));
        return cnt != null && cnt > 0;
    }

    /**
     * 连续打卡：从最近打卡日期开始，向前往回数连续的天数。
     * 若最近日期早于昨天，连续=0。
     */
    private int computeStreak(Set<LocalDate> dates) {
        if (dates == null || dates.isEmpty()) return 0;
        LocalDate today = LocalDate.now(ZONE);
        LocalDate cursor = dates.contains(today) ? today
                : (dates.contains(today.minusDays(1)) ? today.minusDays(1) : null);
        if (cursor == null) return 0;
        int streak = 0;
        while (dates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private LocalDate toLocalDate(Date date) {
        if (date == null) return null;
        return date.toInstant().atZone(ZONE).toLocalDate();
    }

    private Date toDate(LocalDate localDate) {
        if (localDate == null) return null;
        return Date.from(localDate.atStartOfDay(ZONE).toInstant());
    }

    private Date parseDate(String s) {
        if (!StringUtils.hasText(s)) return null;
        try {
            return toDate(LocalDate.parse(s, DATE_FMT));
        } catch (Exception e) {
            return null;
        }
    }
}
