package com.club.platform.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

/**
 * 注册请求
 */
@Data
public class RegisterDTO {

    @NotBlank(message = "账号不能为空")
    @Size(min = 4, max = 32, message = "账号长度需在 4-32 个字符之间")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "账号只能包含字母、数字和下划线")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6-32 个字符之间")
    private String password;

    @NotBlank(message = "姓名不能为空")
    @Size(max = 64, message = "姓名过长")
    private String realName;

    @NotBlank(message = "学号不能为空")
    @Size(max = 32, message = "学号过长")
    private String studentNo;

    @NotNull(message = "性别不能为空")
    @Min(value = 0, message = "性别取值有误")
    @Max(value = 2, message = "性别取值有误")
    private Integer gender;

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Email(message = "邮箱格式不正确")
    private String email;

    @Size(max = 100, message = "学院名称过长")
    private String college;

    @Size(max = 100, message = "专业名称过长")
    private String major;

    @Size(max = 64, message = "班级名称过长")
    private String className;
}
