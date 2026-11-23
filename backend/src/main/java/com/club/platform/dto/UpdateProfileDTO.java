package com.club.platform.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改个人资料请求
 */
@Data
public class UpdateProfileDTO {

    @Size(max = 64, message = "姓名过长")
    private String realName;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Email(message = "邮箱格式不正确")
    private String email;

    @Size(max = 100, message = "学院名称过长")
    private String college;

    @Size(max = 100, message = "专业名称过长")
    private String major;

    @Size(max = 64, message = "班级名称过长")
    private String className;

    @Size(max = 255, message = "头像地址过长")
    private String avatar;

    private Integer gender;
}
