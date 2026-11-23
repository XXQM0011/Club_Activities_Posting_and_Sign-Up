package com.club.platform.security;

import com.club.platform.common.BusinessException;
import com.club.platform.common.ResultCode;
import com.club.platform.constant.RoleCode;
import com.club.platform.security.annotation.Anonymous;
import com.club.platform.security.annotation.RequirePermission;
import com.club.platform.security.annotation.RequireRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 认证与鉴权拦截器
 * <p>1) 解析 JWT 写入 ThreadLocal；2) 校验 @RequireRole / @RequirePermission。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    @Value("${club.jwt.header:Authorization}")
    private String header;

    @Value("${club.jwt.prefix:Bearer }")
    private String prefix;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 放行预检请求
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        // ---------------- 1. 解析 token ----------------
        String token = resolveToken(request);
        LoginUser loginUser = null;
        if (StringUtils.hasText(token)) {
            try {
                loginUser = jwtUtil.parseToken(token);
                UserContext.set(loginUser);
            } catch (BusinessException e) {
                // token 无效：若接口允许匿名则放行，否则抛给全局异常处理器
                if (!isAnonymous(handlerMethod)) {
                    throw e;
                }
            }
        }

        // ---------------- 2. 登录校验 ----------------
        if (loginUser == null && !isAnonymous(handlerMethod)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (loginUser == null) {
            return true;
        }

        // ---------------- 3. 角色校验（方法优先于类） ----------------
        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        }
        if (requireRole != null && !checkRole(loginUser, requireRole)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }

        // ---------------- 4. 权限点校验 ----------------
        RequirePermission requirePermission = handlerMethod.getMethodAnnotation(RequirePermission.class);
        if (requirePermission == null) {
            requirePermission = handlerMethod.getBeanType().getAnnotation(RequirePermission.class);
        }
        if (requirePermission != null) {
            // 管理员默认拥有全部权限
            if (!loginUser.hasRole(RoleCode.ADMIN)) {
                for (String perm : requirePermission.value()) {
                    if (!loginUser.hasPermission(perm)) {
                        throw new BusinessException(ResultCode.FORBIDDEN, "缺少权限：" + perm);
                    }
                }
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    /**
     * 方法或类上标注 @Anonymous 则允许匿名
     */
    private boolean isAnonymous(HandlerMethod handlerMethod) {
        return handlerMethod.getMethodAnnotation(Anonymous.class) != null
                || handlerMethod.getBeanType().getAnnotation(Anonymous.class) != null;
    }

    private boolean checkRole(LoginUser loginUser, RequireRole requireRole) {
        // 管理员拥有全部接口的通行证
        if (loginUser.hasRole(RoleCode.ADMIN)) {
            return true;
        }
        String[] roles = requireRole.value();
        if (requireRole.requireAll()) {
            for (String role : roles) {
                if (!loginUser.hasRole(role)) {
                    return false;
                }
            }
            return true;
        }
        return loginUser.hasAnyRole(roles);
    }

    /**
     * 从请求头或请求参数中提取 token
     */
    private String resolveToken(HttpServletRequest request) {
        String value = request.getHeader(header);
        if (StringUtils.hasText(value)) {
            if (StringUtils.hasText(prefix) && value.startsWith(prefix)) {
                return value.substring(prefix.length()).trim();
            }
            return value.trim();
        }
        // 小程序部分场景不方便设置 header，允许 query 传 token
        return request.getParameter("token");
    }
}
