package com.example.scuser.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.curry.model.User;
import com.example.scuser.dto.RegisterRequest;
import response.ResponseDto;

import javax.servlet.http.HttpServletResponse;
import java.util.Map;

public interface UserService extends IService<User> {

    /**
     * 用户注册
     */
    ResponseDto<User> register(RegisterRequest request);

    /**
     * 注册前发送邮箱验证码（六位数字，3 分钟内有效）
     */
    ResponseDto<User> sendEmailCode(String email);

    /**
     * 用户登录。expectedUType 非空时校验账号类型与登录入口一致，不一致直接拒绝。
     * <p>失败会累计 login_fail_count，达到阈值会分级锁定；成功清零计数。</p>
     */
    ResponseDto<User> login(String uName, String password, Integer expectedUType);

    /**
     * 管理员手动解封：login_fail_count / lock_until / manual_unlock 全部清零。
     */
    ResponseDto<User> unlockByAdmin(Integer uId);

    /**
     * 按用户名累计一次失败计数，并按阈值触发分级锁定。
     * <p>用于验证码错误、其他前置校验失败等场景（这些场景没有走到密码校验，但属于"登录尝试失败"，应计入锁定窗口）。</p>
     * <p>账号不存在时不做任何动作，避免暴露账号是否存在。</p>
     * @return 本次累计后若触发锁定，返回面向用户的提示文案；否则返回 null。
     */
    String recordLoginFailure(String uName);

    /**
     * 管理员直接新增账号（任意用户类型，免验证码）
     */
    ResponseDto<User> addByAdmin(User user);

    /**
     * 管理员逻辑删除用户：用户名改为 原名_del_{uId}、手机号置空以释放唯一索引
     */
    ResponseDto<User> deleteByAdmin(Integer uId);

    /**
     * 分页查询用户
     */
    ResponseDto<User> queryUser(String key, Integer gender, String birthdayStart,
                                String birthdayEnd, Integer uType, int pageNo, int pageSize);

    /**
     * 发送短信验证码（模拟）：根据手机号定位用户并生成验证码
     */
    ResponseDto<User> sendSmsCode(String phone);

    /**
     * 校验验证码并重置密码
     */
    ResponseDto<User> resetPassword(String phone, String code, String newPassword);

    /**
     * 根据用户ID查询用户基本信息（不含密码）
     */
    ResponseDto<User> getDetailById(Integer uId);

    /**
     * 修改用户基本信息（realName/gender/phone/birthday）
     */
    ResponseDto<User> updateProfile(User user);

    /**
     * 管理员驾驶舱：用户总量、按类型构成、今日新增注册数。
     */
    ResponseDto<User> statisticsOverview();

    /**
     * 管理员驾驶舱：用户按省份分布统计（基于收货地址省份）。
     */
    ResponseDto<Map<String, Object>> statisticsUserDistribution();

    /**
     * 按查询条件导出用户列表为 Excel（EasyExcel）
     */
    void export(String key, Integer gender, String birthdayStart, String birthdayEnd,
                Integer uType, HttpServletResponse response) throws Exception;
}
