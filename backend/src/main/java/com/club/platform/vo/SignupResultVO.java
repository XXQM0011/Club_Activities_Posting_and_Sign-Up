package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 报名结果视图
 */
@Data
public class SignupResultVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 报名状态：1已通过 0待审核 3候补中 */
    private Integer status;

    /** 候补序号（仅候补时有值） */
    private Integer waitlistNo;

    /** 友好提示 */
    private String message;

    public static SignupResultVO approved() {
        SignupResultVO vo = new SignupResultVO();
        vo.setStatus(1);
        vo.setMessage("报名成功");
        return vo;
    }

    public static SignupResultVO pending() {
        SignupResultVO vo = new SignupResultVO();
        vo.setStatus(0);
        vo.setMessage("报名已提交，等待负责人审核");
        return vo;
    }

    public static SignupResultVO waitlist(int no) {
        SignupResultVO vo = new SignupResultVO();
        vo.setStatus(3);
        vo.setWaitlistNo(no);
        vo.setMessage("名额已满，你已进入候补队列，当前排第 " + no + " 位");
        return vo;
    }
}
