package com.club.platform.controller;

import com.alibaba.excel.EasyExcel;
import com.club.platform.common.PageResult;
import com.club.platform.common.Result;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.SignupAuditDTO;
import com.club.platform.dto.SignupQueryDTO;
import com.club.platform.security.annotation.OperationLog;
import com.club.platform.security.annotation.RequireRole;
import com.club.platform.service.SignupService;
import com.club.platform.vo.SignupResultVO;
import com.club.platform.vo.SignupVO;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 报名接口
 * <p>报名 / 取消 / 名单 / 审核 / 导出</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/signup")
@RequiredArgsConstructor
public class SignupController {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final SignupService signupService;

    /**
     * 报名
     */
    @PostMapping("/{activityId}")
    @OperationLog(module = "报名管理", value = "活动报名")
    public Result<SignupResultVO> signup(@PathVariable Long activityId) {
        SignupResultVO result = signupService.signup(activityId);
        String message = switch (result.getStatus()) {
            case 1 -> "报名成功";
            case 3 -> "名额已满，已进入候补队列，序号 " + result.getWaitlistNo();
            default -> "已提交报名，等待负责人审核";
        };
        return Result.success(message, result);
    }

    /**
     * 取消报名
     */
    @PostMapping("/{signupId}/cancel")
    @OperationLog(module = "报名管理", value = "取消报名")
    public Result<Void> cancel(@PathVariable Long signupId) {
        signupService.cancel(signupId);
        return Result.success("已取消报名", null);
    }

    /**
     * 我的报名列表
     */
    @GetMapping("/my")
    public Result<PageResult<SignupVO>> my(SignupQueryDTO query) {
        return Result.success(signupService.mySignups(query));
    }

    /**
     * 我在某活动的报名记录
     */
    @GetMapping("/my/{activityId}")
    public Result<SignupVO> myOfActivity(@PathVariable Long activityId) {
        return Result.success(signupService.mySignupOf(activityId));
    }

    /**
     * 某活动的报名名单（负责人/管理员）
     */
    @GetMapping("/activity/{activityId}")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    public Result<PageResult<SignupVO>> activitySignups(@PathVariable Long activityId,
                                                        SignupQueryDTO query) {
        return Result.success(signupService.activitySignups(activityId, query));
    }

    /**
     * 审核报名
     */
    @PostMapping("/{signupId}/audit")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    @OperationLog(module = "报名管理", value = "审核报名")
    public Result<Void> audit(@PathVariable Long signupId, @RequestBody @Valid SignupAuditDTO dto) {
        signupService.auditSignup(signupId, dto);
        return Result.success(dto.getResult() == 1 ? "已通过" : "已拒绝", null);
    }

    /**
     * 移除报名
     */
    @DeleteMapping("/{signupId}")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    @OperationLog(module = "报名管理", value = "移除报名")
    public Result<Void> remove(@PathVariable Long signupId) {
        signupService.removeSignup(signupId);
        return Result.success("已移除", null);
    }

    /**
     * 导出报名名单为 Excel（EasyExcel）
     */
    @GetMapping("/activity/{activityId}/export")
    @RequireRole({RoleCode.LEADER, RoleCode.ADMIN})
    @OperationLog(module = "报名管理", value = "导出报名名单", saveParams = false)
    public void export(@PathVariable Long activityId, HttpServletResponse response) throws IOException {
        List<SignupVO> list = signupService.exportList(activityId);

        List<List<String>> head = new ArrayList<>();
        head.add(List.of("序号"));
        head.add(List.of("姓名"));
        head.add(List.of("学号"));
        head.add(List.of("账号"));
        head.add(List.of("学院"));
        head.add(List.of("专业"));
        head.add(List.of("班级"));
        head.add(List.of("手机号"));
        head.add(List.of("报名状态"));
        head.add(List.of("候补序号"));
        head.add(List.of("报名时间"));
        head.add(List.of("签到状态"));
        head.add(List.of("审核时间"));
        head.add(List.of("备注"));

        List<List<Object>> data = new ArrayList<>(list.size());
        int index = 1;
        for (SignupVO vo : list) {
            List<Object> row = new ArrayList<>(head.size());
            row.add(index++);
            row.add(vo.getRealName());
            row.add(vo.getStudentNo());
            row.add(vo.getUsername());
            row.add(vo.getCollege());
            row.add(vo.getMajor());
            row.add(vo.getClassName());
            row.add(vo.getPhone());
            row.add(vo.getStatusText());
            row.add(vo.getWaitlistNo() != null && vo.getWaitlistNo() > 0 ? vo.getWaitlistNo() : "");
            row.add(vo.getSignupTime() == null ? "" : vo.getSignupTime().format(DTF));
            row.add(vo.getCheckinStatus() != null && vo.getCheckinStatus() == 1 ? "已签到" : "未签到");
            row.add(vo.getAuditTime() == null ? "" : vo.getAuditTime().format(DTF));
            row.add(vo.getRemark());
            data.add(row);
        }

        String fileName = URLEncoder.encode("活动报名名单_" + activityId + "_"
                + System.currentTimeMillis() + ".xlsx", StandardCharsets.UTF_8);
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        response.setHeader("Content-Disposition", "attachment;filename*=UTF-8''" + fileName);

        EasyExcel.write(response.getOutputStream())
                .head(head)
                .sheet("报名名单")
                .doWrite(data);
        log.info("导出报名名单 activityId={} 共 {} 条", activityId, list.size());
    }
}
