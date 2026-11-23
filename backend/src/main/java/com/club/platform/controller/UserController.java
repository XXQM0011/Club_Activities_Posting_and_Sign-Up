package com.club.platform.controller;

import com.club.platform.common.PageResult;
import com.club.platform.common.Result;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.UserQueryDTO;
import com.club.platform.dto.UserSaveDTO;
import com.club.platform.security.annotation.OperationLog;
import com.club.platform.security.annotation.RequireRole;
import com.club.platform.service.UserService;
import com.club.platform.vo.UserVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 用户与角色权限管理接口（管理员）
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * 用户分页列表
     */
    @GetMapping("/page")
    @RequireRole(RoleCode.ADMIN)
    public Result<PageResult<UserVO>> page(UserQueryDTO query) {
        return Result.success(userService.page(query));
    }

    /**
     * 用户详情
     */
    @GetMapping("/{id}")
    @RequireRole(RoleCode.ADMIN)
    public Result<UserVO> detail(@PathVariable Long id) {
        return Result.success(userService.detail(id));
    }

    /**
     * 新增/编辑用户
     */
    @PostMapping
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "用户管理", value = "保存用户")
    public Result<Long> save(@RequestBody @Valid UserSaveDTO dto) {
        return Result.success("保存成功", userService.save(dto));
    }

    /**
     * 删除用户
     */
    @DeleteMapping("/{id}")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "用户管理", value = "删除用户")
    public Result<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return Result.success("删除成功", null);
    }

    /**
     * 启用/禁用用户
     */
    @PutMapping("/{id}/status")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "用户管理", value = "修改用户状态")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        userService.updateStatus(id, status);
        return Result.success(status == 1 ? "已启用" : "已禁用", null);
    }

    /**
     * 重置密码
     */
    @PutMapping("/{id}/reset-password")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "用户管理", value = "重置密码")
    public Result<String> resetPassword(@PathVariable Long id) {
        String pwd = userService.resetPassword(id);
        return Result.success("密码已重置为：" + pwd, pwd);
    }

    /**
     * 分配角色
     */
    @PutMapping("/{id}/roles")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "用户管理", value = "分配角色")
    public Result<Void> bindRoles(@PathVariable Long id, @RequestBody List<String> roleCodes) {
        userService.bindRoles(id, roleCodes);
        return Result.success("角色已更新", null);
    }

    // ==================== 角色与权限 ====================

    /**
     * 角色列表（含权限ID）
     */
    @GetMapping("/roles")
    @RequireRole(RoleCode.ADMIN)
    public Result<List<Map<String, Object>>> roles() {
        return Result.success(userService.listRoles());
    }

    /**
     * 权限列表
     */
    @GetMapping("/permissions")
    @RequireRole(RoleCode.ADMIN)
    public Result<List<Map<String, Object>>> permissions() {
        return Result.success(userService.listPermissions());
    }

    /**
     * 配置角色权限
     */
    @PutMapping("/roles/{roleId}/permissions")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "权限管理", value = "配置角色权限")
    public Result<Void> updateRolePermissions(@PathVariable Long roleId,
                                              @RequestBody List<Long> permissionIds) {
        userService.updateRolePermissions(roleId, permissionIds);
        return Result.success("权限已更新", null);
    }
}
