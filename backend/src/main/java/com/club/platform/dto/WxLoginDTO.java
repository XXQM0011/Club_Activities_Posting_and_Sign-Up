package com.club.platform.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 微信小程序登录请求：wx.login 得到的 code
 */
@Data
public class WxLoginDTO {

    @NotBlank(message = "微信登录 code 不能为空")
    private String code;

    /** 可选：绑定时使用的学号 */
    private String studentNo;

    /** 可选：昵称与头像（微信已不返回真实昵称，仅作展示） */
    private String nickName;

    private String avatarUrl;
}
