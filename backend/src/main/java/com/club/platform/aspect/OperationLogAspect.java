package com.club.platform.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.club.platform.entity.SysOperationLog;
import com.club.platform.mapper.SysOperationLogMapper;
import com.club.platform.security.LoginUser;
import com.club.platform.security.UserContext;
import com.club.platform.security.annotation.OperationLog;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.lang.reflect.Method;
import java.util.*;

/**
 * 操作日志切面
 * <p>记录 谁 / 什么时候 / 做了什么 / 结果如何 / 耗时多少 / 来源 IP，
 * 并对密码等敏感字段做脱敏。</p>
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    /** 需要脱敏的参数名 */
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "oldPassword", "newPassword", "confirmPassword",
            "token", "secret", "openid"
    );

    private final SysOperationLogMapper logMapper;
    private final ObjectMapper objectMapper;

    @Around("@annotation(operationLog)")
    public Object around(ProceedingJoinPoint point, OperationLog operationLog) throws Throwable {
        long start = System.currentTimeMillis();
        boolean success = true;
        String errorMsg = null;
        Object result;
        try {
            result = point.proceed();
            return result;
        } catch (Throwable e) {
            success = false;
            errorMsg = trim(e.getMessage(), 500);
            throw e;
        } finally {
            try {
                save(point, operationLog, success, errorMsg, System.currentTimeMillis() - start);
            } catch (Exception e) {
                // 日志失败不影响主流程
                log.warn("操作日志记录失败: {}", e.getMessage());
            }
        }
    }

    private void save(ProceedingJoinPoint point, OperationLog annotation,
                      boolean success, String errorMsg, long cost) {
        SysOperationLog entity = new SysOperationLog();

        LoginUser user = UserContext.get();
        if (user != null) {
            entity.setUserId(user.getUserId());
            entity.setUsername(user.getUsername());
        }

        MethodSignature signature = (MethodSignature) point.getSignature();
        Method method = signature.getMethod();
        entity.setModule(annotation.module());
        entity.setOperation(annotation.value());
        entity.setMethod(method.getDeclaringClass().getSimpleName() + "." + method.getName());

        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            HttpServletRequest request = attrs.getRequest();
            entity.setRequestUri(request.getRequestURI());
            entity.setIp(clientIp(request));
        }

        if (annotation.saveParams()) {
            entity.setParams(trim(buildParams(point, signature), 2000));
        }

        entity.setCostTime(cost);
        entity.setSuccess(success ? 1 : 0);
        entity.setErrorMsg(errorMsg);

        logMapper.insert(entity);
    }

    /**
     * 序列化方法参数，脱敏 + 忽略文件与 Servlet 对象
     */
    private String buildParams(ProceedingJoinPoint point, MethodSignature signature) {
        String[] names = signature.getParameterNames();
        Object[] args = point.getArgs();
        if (args == null || args.length == 0) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (arg == null
                    || arg instanceof MultipartFile
                    || arg instanceof HttpServletRequest
                    || arg instanceof jakarta.servlet.http.HttpServletResponse) {
                continue;
            }
            String name = names != null && i < names.length ? names[i] : ("arg" + i);
            if (SENSITIVE_KEYS.contains(name)) {
                map.put(name, "******");
                continue;
            }
            map.put(name, arg);
        }
        if (map.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return map.toString();
        }
    }

    /**
     * 获取真实客户端 IP（考虑反向代理）
     */
    private String clientIp(HttpServletRequest request) {
        String[] headers = {"X-Forwarded-For", "X-Real-IP", "Proxy-Client-IP", "WL-Proxy-Client-IP"};
        for (String header : headers) {
            String ip = request.getHeader(header);
            if (ip != null && !ip.isBlank() && !"unknown".equalsIgnoreCase(ip)) {
                int idx = ip.indexOf(',');
                return idx > 0 ? ip.substring(0, idx).trim() : ip.trim();
            }
        }
        return request.getRemoteAddr();
    }

    private String trim(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
