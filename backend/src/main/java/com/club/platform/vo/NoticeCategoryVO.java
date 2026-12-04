package com.club.platform.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 通知分类视图（前端 tab 渲染用）
 */
@Data
public class NoticeCategoryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 分类编码 1-4 */
    private Integer code;

    /** 分类名称 */
    private String text;

    /** 分类说明 */
    private String desc;

    /** 可见角色，空数组表示全体可见 */
    private List<String> roles;

    public static NoticeCategoryVO of(Integer code, String text, String desc, List<String> roles) {
        NoticeCategoryVO vo = new NoticeCategoryVO();
        vo.setCode(code);
        vo.setText(text);
        vo.setDesc(desc);
        vo.setRoles(roles);
        return vo;
    }
}
