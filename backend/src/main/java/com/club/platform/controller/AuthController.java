package com.club.platform.controller;

import com.club.platform.common.Result;
import com.club.platform.dto.ChangePasswordDTO;
import com.club.platform.dto.LoginDTO;
import com.club.platform.dto.RegisterDTO;
import com.club.platform.dto.UpdateProfileDTO;
import com.club.platform.service.AuthService;
import com.club.platform.vo.LoginVO;
import com.club.platform.vo.UserInfoVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 认证相关接口
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * 账号密码登录
     */
    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody @Valid LoginDTO dto) {
        return Result.success("登录成功", authService.login(dto));
    }

    /**
     * 学生注册
     */
    @PostMapping("/register")
    public Result<Long> register(@RequestBody @Valid RegisterDTO dto) {
        return Result.success("注册成功", authService.register(dto));
    }

    /**
     * 当前登录用户信息
     */
    @GetMapping("/me")
    public Result<UserInfoVO> me() {
        return Result.success(authService.currentUser());
    }

    /**
     * 修改个人资料
     */
    @PutMapping("/profile")
    public Result<Void> updateProfile(@RequestBody @Valid UpdateProfileDTO dto) {
        authService.updateProfile(dto);
        return Result.success("资料已更新", null);
    }

    /**
     * 修改密码
     */
    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody @Valid ChangePasswordDTO dto) {
        authService.changePassword(dto);
        return Result.success("密码已修改，请重新登录", null);
    }

    /**
     * 退出登录
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.success("已退出登录", null);
    }
}
