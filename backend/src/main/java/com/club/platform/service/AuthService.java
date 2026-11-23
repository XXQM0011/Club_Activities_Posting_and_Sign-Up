package com.club.platform.service;

import com.club.platform.common.BusinessException;
import com.club.platform.common.ResultCode;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.*;
import com.club.platform.entity.SysRole;
import com.club.platform.entity.SysUser;
import com.club.platform.entity.SysUserRole;
import com.club.platform.mapper.SysRoleMapper;
import com.club.platform.mapper.SysUserMapper;
import com.club.platform.mapper.SysUserRoleMapper;
import com.club.platform.security.JwtUtil;
import com.club.platform.security.LoginUser;
import com.club.platform.security.UserContext;
import com.club.platform.vo.LoginVO;
import com.club.platform.vo.UserInfoVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 认证服务：登录、注册、当前用户、改密
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /**
     * 账号密码登录
     */
    public LoginVO login(LoginDTO dto) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.LOGIN_FAILED);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ResultCode.ACCOUNT_DISABLED);
        }

        List<String> roles = userMapper.selectRoleCodes(user.getId());
        List<String> perms = userMapper.selectPermCodes(user.getId());
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), roles, perms);

        // 更新最后登录信息
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setLastLoginTime(LocalDateTime.now());
        update.setLastLoginIp(clientIp());
        userMapper.updateById(update);

        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setAvatar(user.getAvatar());
        vo.setRoles(roles);
        vo.setPermissions(perms);
        vo.setExpiresIn(jwtUtil.getExpireSeconds());
        return vo;
    }

    /**
     * 学生注册（默认分配 STUDENT 角色）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long register(RegisterDTO dto) {
        Long nameCount = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (nameCount != null && nameCount > 0) {
            throw new BusinessException(ResultCode.USERNAME_EXISTS);
        }
        Long noCount = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getStudentNo, dto.getStudentNo()));
        if (noCount != null && noCount > 0) {
            throw new BusinessException(ResultCode.STUDENT_NO_EXISTS);
        }

        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setRealName(dto.getRealName());
        user.setStudentNo(dto.getStudentNo());
        user.setGender(dto.getGender());
        user.setPhone(dto.getPhone());
        user.setEmail(dto.getEmail());
        user.setCollege(dto.getCollege());
        user.setMajor(dto.getMajor());
        user.setClassName(dto.getClassName());
        user.setStatus(1);
        userMapper.insert(user);

        // 绑定学生角色
        SysRole studentRole = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, RoleCode.STUDENT));
        if (studentRole != null) {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(user.getId());
            ur.setRoleId(studentRole.getId());
            userRoleMapper.insert(ur);
        }
        return user.getId();
    }

    /**
     * 当前登录用户信息
     */
    public UserInfoVO currentUser() {
        LoginUser loginUser = UserContext.require();
        SysUser user = userMapper.selectById(loginUser.getUserId());
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        UserInfoVO vo = new UserInfoVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setStudentNo(user.getStudentNo());
        vo.setGender(user.getGender());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setAvatar(user.getAvatar());
        vo.setCollege(user.getCollege());
        vo.setMajor(user.getMajor());
        vo.setClassName(user.getClassName());
        vo.setStatus(user.getStatus());
        vo.setLastLoginTime(user.getLastLoginTime());
        vo.setCreateTime(user.getCreateTime());

        List<String> roles = userMapper.selectRoleCodes(user.getId());
        vo.setRoles(roles);
        vo.setPermissions(userMapper.selectPermCodes(user.getId()));
        if (!roles.isEmpty()) {
            List<SysRole> roleList = roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                    .in(SysRole::getRoleCode, roles));
            vo.setRoleNames(roleList.stream().map(SysRole::getRoleName).collect(Collectors.toList()));
        }
        return vo;
    }

    /**
     * 修改个人资料
     */
    public void updateProfile(UpdateProfileDTO dto) {
        Long userId = UserContext.getUserId();
        SysUser update = new SysUser();
        update.setId(userId);
        update.setRealName(dto.getRealName());
        update.setPhone(dto.getPhone());
        update.setEmail(dto.getEmail());
        update.setCollege(dto.getCollege());
        update.setMajor(dto.getMajor());
        update.setClassName(dto.getClassName());
        update.setAvatar(dto.getAvatar());
        update.setGender(dto.getGender());
        userMapper.updateById(update);
    }

    /**
     * 修改密码
     */
    public void changePassword(ChangePasswordDTO dto) {
        Long userId = UserContext.getUserId();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.OLD_PASSWORD_ERROR);
        }
        SysUser update = new SysUser();
        update.setId(userId);
        update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        userMapper.updateById(update);
    }

    /**
     * 退出登录（JWT 无状态，前端清除 token 即可；此处仅记录日志）
     */
    public void logout() {
        Long userId = UserContext.getUserIdOrNull();
        log.info("用户 {} 退出登录", userId);
    }

    private String clientIp() {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) {
                return null;
            }
            var request = attrs.getRequest();
            String ip = request.getHeader("X-Forwarded-For");
            if (StringUtils.hasText(ip) && !"unknown".equalsIgnoreCase(ip)) {
                return ip.split(",")[0].trim();
            }
            ip = request.getHeader("X-Real-IP");
            if (StringUtils.hasText(ip) && !"unknown".equalsIgnoreCase(ip)) {
                return ip;
            }
            return request.getRemoteAddr();
        } catch (Exception e) {
            return null;
        }
    }
}
