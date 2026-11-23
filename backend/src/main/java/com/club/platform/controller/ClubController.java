package com.club.platform.controller;

import com.club.platform.common.PageResult;
import com.club.platform.common.Result;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.CategorySaveDTO;
import com.club.platform.dto.ClubQueryDTO;
import com.club.platform.dto.ClubSaveDTO;
import com.club.platform.entity.ClubCategory;
import com.club.platform.security.UserContext;
import com.club.platform.security.annotation.OperationLog;
import com.club.platform.security.annotation.RequireRole;
import com.club.platform.service.ClubService;
import com.club.platform.vo.ClubMemberVO;
import com.club.platform.vo.ClubVO;
import com.club.platform.vo.MyClubVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 社团接口
 */
@RestController
@RequestMapping("/api/club")
@RequiredArgsConstructor
public class ClubController {

    private final ClubService clubService;

    // ==================== 社团分类 ====================

    /**
     * 社团分类列表（公开）
     */
    @GetMapping("/category/list")
    public Result<List<ClubCategory>> listCategories() {
        return Result.success(clubService.listCategories());
    }

    /**
     * 新增/编辑社团分类
     */
    @PostMapping("/category")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "社团分类", value = "保存社团分类")
    public Result<Long> saveCategory(@RequestBody @Valid CategorySaveDTO dto) {
        return Result.success("保存成功", clubService.saveCategory(dto));
    }

    /**
     * 删除社团分类
     */
    @DeleteMapping("/category/{id}")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "社团分类", value = "删除社团分类")
    public Result<Void> deleteCategory(@PathVariable Long id) {
        clubService.deleteCategory(id);
        return Result.success("删除成功", null);
    }

    // ==================== 社团 ====================

    /**
     * 社团分页列表（支持类型、关键词、状态筛选）
     */
    @GetMapping("/page")
    public Result<PageResult<ClubVO>> page(ClubQueryDTO query) {
        return Result.success(clubService.pageClubs(query));
    }

    /**
     * 全部正常社团（下拉选择用）
     */
    @GetMapping("/list")
    public Result<List<ClubVO>> list() {
        ClubQueryDTO query = new ClubQueryDTO();
        query.setStatus(1);
        query.setSize(200L);
        return Result.success(clubService.pageClubs(query).getRecords());
    }

    /**
     * 社团详情
     */
    @GetMapping("/{id}")
    public Result<ClubVO> detail(@PathVariable Long id) {
        return Result.success(clubService.detail(id));
    }

    /**
     * 新增社团
     */
    @PostMapping
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "社团管理", value = "保存社团")
    public Result<Long> save(@RequestBody @Valid ClubSaveDTO dto) {
        return Result.success("保存成功", clubService.saveClub(dto));
    }

    /**
     * 编辑社团
     * <p>管理员可改全部字段；负责人仅可改自己社团的名称/类型/LOGO/简介。</p>
     */
    @PutMapping
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    @OperationLog(module = "社团管理", value = "编辑社团")
    public Result<Long> update(@RequestBody @Valid ClubSaveDTO dto) {
        return Result.success("保存成功", clubService.saveClub(dto));
    }

    /**
     * 删除社团
     */
    @DeleteMapping("/{id}")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "社团管理", value = "删除社团")
    public Result<Void> delete(@PathVariable Long id) {
        clubService.deleteClub(id);
        return Result.success("删除成功", null);
    }

    /**
     * 我负责的社团（负责人）
     */
    @GetMapping("/mine")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    public Result<List<ClubVO>> mine() {
        return Result.success(clubService.listByPresident(UserContext.getUserId()));
    }

    /**
     * 我加入的社团（学生端「我的社团」）
     */
    @GetMapping("/joined")
    public Result<PageResult<MyClubVO>> joined(ClubQueryDTO query) {
        return Result.success(clubService.pageMyJoinedClubs(query));
    }

    /**
     * 我加入的社团数量
     */
    @GetMapping("/joined/count")
    public Result<Long> joinedCount() {
        return Result.success(clubService.countMyJoinedClubs());
    }

    // ==================== 成员 ====================

    /**
     * 社团成员列表
     */
    @GetMapping("/{id}/members")
    public Result<List<ClubMemberVO>> members(@PathVariable Long id) {
        return Result.success(clubService.listMembers(id));
    }

    /**
     * 申请加入社团
     */
    @PostMapping("/{id}/join")
    @OperationLog(module = "社团管理", value = "加入社团")
    public Result<Void> join(@PathVariable Long id) {
        clubService.joinClub(id);
        return Result.success("已加入社团", null);
    }

    /**
     * 退出社团
     */
    @PostMapping("/{id}/quit")
    @OperationLog(module = "社团管理", value = "退出社团")
    public Result<Void> quit(@PathVariable Long id) {
        clubService.quitClub(id);
        return Result.success("已退出社团", null);
    }

    @DeleteMapping("/{id}/members/{userId}")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    @OperationLog(module = "社团管理", value = "移除成员")
    public Result<Void> removeMember(@PathVariable Long id, @PathVariable Long userId) {
        clubService.removeMember(id, userId);
        return Result.success("已移除", null);
    }
}
