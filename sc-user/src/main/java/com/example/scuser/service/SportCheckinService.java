package com.example.scuser.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.curry.model.SportCheckin;
import response.ResponseDto;

import java.util.List;
import java.util.Map;

public interface SportCheckinService extends IService<SportCheckin> {

    ResponseDto<SportCheckin> addCheckin(SportCheckin checkin, Long userId);

    ResponseDto<SportCheckin> updateCheckin(SportCheckin checkin, Long userId);

    ResponseDto<SportCheckin> deleteCheckin(Long id, Long userId);

    ResponseDto<SportCheckin> listCheckin(Long userId, String startDate, String endDate);

    /** 返回当月有打卡的日期集合（yyyy-MM-dd） */
    ResponseDto<List<String>> calendar(Long userId, String month);

    /** 统计：连续天数 / 本周天数 / 指定月天数（yyyy-MM，空则当月）/ 总时长 / 总次数 */
    ResponseDto<Map<String, Object>> stats(Long userId, String month);

    /** 启用状态的运动类型字典（来自 sys_dict_data，dict_type=sport_type） */
    ResponseDto<List<Map<String, Object>>> typeList();
}
