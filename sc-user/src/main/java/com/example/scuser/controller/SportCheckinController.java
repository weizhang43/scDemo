package com.example.scuser.controller;

import com.curry.model.SportCheckin;
import com.curry.model.SportCheckinSetting;
import com.curry.model.annotation.OpLog;
import com.curry.model.auth.AuthConstant;
import com.example.scuser.service.SportCheckinService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import response.ResponseDto;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/user/sportCheckin")
public class SportCheckinController {

    @Autowired
    private SportCheckinService sportCheckinService;

    @OpLog(module = "运动打卡", type = OpLog.OpType.ADD, description = "新增打卡")
    @PostMapping("/add")
    public ResponseDto<SportCheckin> add(@RequestBody SportCheckin checkin,
                                         @RequestHeader(value = AuthConstant.HEADER_X_USER_ID, required = false) Long userId) {
        return sportCheckinService.addCheckin(checkin, userId);
    }

    @OpLog(module = "运动打卡", type = OpLog.OpType.UPDATE, description = "修改打卡")
    @PutMapping("/update")
    public ResponseDto<SportCheckin> update(@RequestBody SportCheckin checkin,
                                            @RequestHeader(value = AuthConstant.HEADER_X_USER_ID, required = false) Long userId) {
        return sportCheckinService.updateCheckin(checkin, userId);
    }

    @OpLog(module = "运动打卡", type = OpLog.OpType.DELETE, description = "删除打卡")
    @DeleteMapping("/{id}")
    public ResponseDto<SportCheckin> delete(@PathVariable("id") Long id,
                                            @RequestHeader(value = AuthConstant.HEADER_X_USER_ID, required = false) Long userId) {
        return sportCheckinService.deleteCheckin(id, userId);
    }

    @GetMapping("/list")
    public ResponseDto<SportCheckin> list(@RequestParam(value = "startDate", required = false) String startDate,
                                          @RequestParam(value = "endDate", required = false) String endDate,
                                          @RequestHeader(value = AuthConstant.HEADER_X_USER_ID, required = false) Long userId) {
        return sportCheckinService.listCheckin(userId, startDate, endDate);
    }

    @GetMapping("/calendar")
    public ResponseDto<List<String>> calendar(@RequestParam("month") String month,
                                              @RequestHeader(value = AuthConstant.HEADER_X_USER_ID, required = false) Long userId) {
        return sportCheckinService.calendar(userId, month);
    }

    @GetMapping("/stats")
    public ResponseDto<Map<String, Object>> stats(
            @RequestParam(value = "month", required = false) String month,
            @RequestHeader(value = AuthConstant.HEADER_X_USER_ID, required = false) Long userId) {
        return sportCheckinService.stats(userId, month);
    }

    @GetMapping("/typeList")
    public ResponseDto<List<Map<String, Object>>> typeList() {
        return sportCheckinService.typeList();
    }

    @GetMapping("/setting")
    public ResponseDto<Map<String, Object>> getSetting() {
        return sportCheckinService.getSetting();
    }

    @OpLog(module = "运动打卡", type = OpLog.OpType.UPDATE, description = "保存目标设置")
    @PutMapping("/setting")
    public ResponseDto<SportCheckinSetting> saveSetting(@RequestBody SportCheckinSetting setting) {
        return sportCheckinService.saveSetting(setting);
    }
}
