package com.club.platform.controller;

import com.club.platform.common.PageResult;
import com.club.platform.common.Result;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.ActivityAuditDTO;
import com.club.platform.dto.ActivityBatchDeleteDTO;
import com.club.platform.dto.ActivityQueryDTO;
import com.club.platform.dto.ActivitySaveDTO;
import com.club.platform.dto.CategorySaveDTO;
import com.club.platform.entity.ActivityCategory;
import com.club.platform.security.UserContext;
import com.club.platform.security.annotation.OperationLog;
import com.club.platform.security.annotation.RequireRole;
import com.club.platform.service.ActivityService;
import com.club.platform.vo.ActivityDetailVO;
import com.club.platform.vo.ActivityVO;
import com.club.platform.vo.BatchDeleteResultVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 活动接口
 */
@RestController
@RequestMapping("/api/activity")
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityService activityService;

    // ==================== 活动分类 ====================

    /**
     * 活动分类列表（公开）
     */
    @GetMapping("/category/list")
    public Result<List<ActivityCategory>> listCategories() {
        return Result.success(activityService.listCategories());
    }

    /**
     * 新增/编辑活动分类
     */
    @PostMapping("/category")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "活动分类", value = "保存活动分类")
    public Result<Long> saveCategory(@RequestBody @Valid CategorySaveDTO dto) {
        return Result.success("保存成功", activityService.saveCategory(dto));
    }

    /**
     * 删除活动分类
     */
    @DeleteMapping("/category/{id}")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "活动分类", value = "删除活动分类")
    public Result<Void> deleteCategory(@PathVariable Long id) {
        activityService.deleteCategory(id);
        return Result.success("删除成功", null);
    }

    // ==================== 活动 ====================

    /**
     * 活动分页列表（公开，不同角色可见范围不同）
     */
    @GetMapping("/page")
    public Result<PageResult<ActivityVO>> page(ActivityQueryDTO query) {
        return Result.success(activityService.page(query));
    }

    /**
     * 我负责的社团的活动
     */
    @GetMapping("/mine")
    public Result<PageResult<ActivityVO>> mine(ActivityQueryDTO query) {
        query.setMine(true);
        return Result.success(activityService.page(query));
    }

    /**
     * 活动详情
     */
    @GetMapping("/{id}")
    public Result<ActivityDetailVO> detail(@PathVariable Long id) {
        return Result.success(activityService.detail(id, true));
    }

    /**
     * 新增活动
     */
    @PostMapping
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    @OperationLog(module = "活动管理", value = "创建活动")
    public Result<Long> create(@RequestBody @Valid ActivitySaveDTO dto) {
        return Result.success("活动已创建", activityService.create(dto));
    }

    /**
     * 编辑活动
     */
    @PutMapping
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    @OperationLog(module = "活动管理", value = "编辑活动")
    public Result<Void> update(@RequestBody @Valid ActivitySaveDTO dto) {
        activityService.update(dto);
        return Result.success("活动已更新", null);
    }

    /**
     * 提交审核
     */
    @PostMapping("/{id}/submit")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    @OperationLog(module = "活动管理", value = "提交活动审核")
    public Result<Void> submit(@PathVariable Long id) {
        activityService.submit(id);
        return Result.success("已提交审核", null);
    }

    /**
     * 审核活动（管理员）
     */
    @PostMapping("/{id}/audit")
    @RequireRole(RoleCode.ADMIN)
    @OperationLog(module = "活动审核", value = "审核活动")
    public Result<Void> audit(@PathVariable Long id, @RequestBody @Valid ActivityAuditDTO dto) {
        activityService.audit(id, dto);
        return Result.success("审核完成", null);
    }

    /**
     * 删除活动
     */
    @DeleteMapping("/{id}")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    @OperationLog(module = "活动管理", value = "删除活动")
    public Result<Void> delete(@PathVariable Long id) {
        activityService.delete(id);
        return Result.success("删除成功", null);
    }

    /**
     * 批量删除活动
     */
    @DeleteMapping("/batch")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    @OperationLog(module = "活动管理", value = "批量删除活动")
    public Result<BatchDeleteResultVO> batchDelete(@RequestBody @Valid ActivityBatchDeleteDTO dto) {
        BatchDeleteResultVO result = activityService.batchDelete(dto);
        String msg = result.getSkipped().isEmpty()
                ? "已删除 " + result.getDeletedCount() + " 个活动"
                : "已删除 " + result.getDeletedCount() + " 个，跳过 " + result.getSkipped().size() + " 个";
        return Result.success(msg, result);
    }

    /**
     * 取消活动
     */
    @PostMapping("/{id}/cancel")
    @RequireRole({RoleCode.ADMIN, RoleCode.LEADER})
    @OperationLog(module = "活动管理", value = "取消活动")
    public Result<Void> cancel(@PathVariable Long id) {
        activityService.cancel(id);
        return Result.success("活动已取消", null);
    }

    /**
     * 待审核活动数量（管理员工作台用）
     */
    @GetMapping("/pending-count")
    @RequireRole(RoleCode.ADMIN)
    public Result<Long> pendingCount() {
        ActivityQueryDTO query = new ActivityQueryDTO();
        query.setStatus(1);
        query.setSize(1L);
        return Result.success(activityService.page(query).getTotal());
    }

    /**
     * 当前用户是否负责人（前端菜单用）
     */
    @GetMapping("/is-leader")
    public Result<Boolean> isLeader() {
        return Result.success(UserContext.require().hasRole(RoleCode.LEADER));
    }
}
