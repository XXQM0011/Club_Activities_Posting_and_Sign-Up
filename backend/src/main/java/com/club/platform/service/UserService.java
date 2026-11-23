package com.club.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.club.platform.common.BusinessException;
import com.club.platform.common.PageResult;
import com.club.platform.common.ResultCode;
import com.club.platform.constant.RoleCode;
import com.club.platform.dto.UserQueryDTO;
import com.club.platform.dto.UserSaveDTO;
import com.club.platform.entity.*;
import com.club.platform.mapper.*;
import com.club.platform.security.UserContext;
import com.club.platform.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户管理服务（管理员视角）：用户 CRUD、角色分配、角色权限配置
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private static final String DEFAULT_PASSWORD = "123456";

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final CacheService cacheService;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    // ==================== 用户 CRUD ====================

    /**
     * 用户分页列表
     */
    public PageResult<UserVO> page(UserQueryDTO query) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(query.getStatus() != null, SysUser::getStatus, query.getStatus())
                .and(StringUtils.hasText(query.getKeyword()),
                        w -> w.like(SysUser::getUsername, query.getKeyword())
                                .or().like(SysUser::getRealName, query.getKeyword())
                                .or().like(SysUser::getStudentNo, query.getKeyword())
                                .or().like(SysUser::getPhone, query.getKeyword()))
                .orderByDesc(SysUser::getCreateTime);

        // 按角色筛选：先查该角色下的用户ID
        if (StringUtils.hasText(query.getRoleCode())) {
            SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getRoleCode, query.getRoleCode())
                    .last("LIMIT 1"));
            if (role == null) {
                return PageResult.empty(query.getCurrent(), query.getSize());
            }
            List<Long> userIds = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                            .eq(SysUserRole::getRoleId, role.getId()))
                    .stream().map(SysUserRole::getUserId).collect(Collectors.toList());
            if (userIds.isEmpty()) {
                return PageResult.empty(query.getCurrent(), query.getSize());
            }
            wrapper.in(SysUser::getId, userIds);
        }

        Page<SysUser> page = new Page<>(query.getCurrent(), query.getSize());
        Page<SysUser> result = userMapper.selectPage(page, wrapper);
        return PageResult.of(toVOList(result.getRecords()), result.getTotal(),
                result.getCurrent(), result.getSize());
    }

    /**
     * 用户详情
     */
    public UserVO detail(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        List<UserVO> vos = toVOList(List.of(user));
        return vos.isEmpty() ? null : vos.get(0);
    }

    /**
     * 新增/编辑用户
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(UserSaveDTO dto) {
        boolean isCreate = dto.getId() == null;

        // 账号唯一性
        Long sameName = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername().trim())
                .ne(!isCreate, SysUser::getId, dto.getId()));
        if (sameName != null && sameName > 0) {
            throw new BusinessException(ResultCode.USERNAME_EXISTS);
        }
        // 学号唯一性
        if (StringUtils.hasText(dto.getStudentNo())) {
            Long sameNo = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getStudentNo, dto.getStudentNo().trim())
                    .ne(!isCreate, SysUser::getId, dto.getId()));
            if (sameNo != null && sameNo > 0) {
                throw new BusinessException(ResultCode.STUDENT_NO_EXISTS);
            }
        }

        SysUser user = new SysUser();
        user.setUsername(dto.getUsername().trim());
        user.setRealName(dto.getRealName());
        user.setStudentNo(dto.getStudentNo());
        user.setGender(dto.getGender());
        user.setPhone(dto.getPhone());
        user.setEmail(dto.getEmail());
        user.setCollege(dto.getCollege());
        user.setMajor(dto.getMajor());
        user.setClassName(dto.getClassName());
        user.setAvatar(dto.getAvatar());
        user.setStatus(dto.getStatus());

        Long userId;
        if (isCreate) {
            String rawPwd = StringUtils.hasText(dto.getPassword()) ? dto.getPassword() : DEFAULT_PASSWORD;
            user.setPassword(passwordEncoder.encode(rawPwd));
            userMapper.insert(user);
            userId = user.getId();
            log.info("管理员新增用户 id={} username={}", userId, user.getUsername());
        } else {
            userId = dto.getId();
            SysUser exist = userMapper.selectById(userId);
            if (exist == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
            }
            user.setId(userId);
            if (StringUtils.hasText(dto.getPassword())) {
                user.setPassword(passwordEncoder.encode(dto.getPassword()));
            }
            userMapper.updateById(user);
            log.info("管理员修改用户 id={}", userId);
        }

        // 角色分配
        if (dto.getRoles() != null) {
            bindRoles(userId, dto.getRoles());
        } else if (isCreate) {
            bindRoles(userId, List.of(RoleCode.STUDENT));
        }
        return userId;
    }

    /**
     * 删除用户（逻辑删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Long currentId = UserContext.getUserId();
        if (Objects.equals(id, currentId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不能删除当前登录账号");
        }
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        userMapper.deleteById(id);
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
        log.info("删除用户 id={} username={}", id, user.getUsername());
        cacheService.evictStatsAfterCommit();
    }

    /**
     * 启用/禁用
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        if (Objects.equals(id, UserContext.getUserId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不能修改当前登录账号的状态");
        }
        SysUser user = new SysUser();
        user.setId(id);
        user.setStatus(status);
        userMapper.updateById(user);
        cacheService.evictStatsAfterCommit();
    }

    /**
     * 重置密码
     */
    @Transactional(rollbackFor = Exception.class)
    public String resetPassword(Long id) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        userMapper.updateById(user);
        log.info("重置用户密码 id={}", id);
        return DEFAULT_PASSWORD;
    }

    /**
     * 给用户绑定角色（覆盖式）
     */
    @Transactional(rollbackFor = Exception.class)
    public void bindRoles(Long userId, List<String> roleCodes) {
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        if (roleCodes == null || roleCodes.isEmpty()) {
            return;
        }
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .in(SysRole::getRoleCode, roleCodes));
        for (SysRole role : roles) {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(userId);
            ur.setRoleId(role.getId());
            userRoleMapper.insert(ur);
        }
    }

    // ==================== 角色与权限 ====================

    /**
     * 角色列表（含每个角色的权限ID）
     */
    public List<Map<String, Object>> listRoles() {
        List<SysRole> roles = roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .orderByAsc(SysRole::getSort));
        List<Map<String, Object>> list = new ArrayList<>(roles.size());
        for (SysRole role : roles) {
            List<Long> permIds = rolePermissionMapper.selectList(
                            new LambdaQueryWrapper<SysRolePermission>()
                                    .eq(SysRolePermission::getRoleId, role.getId()))
                    .stream().map(SysRolePermission::getPermissionId).collect(Collectors.toList());
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", role.getId());
            map.put("roleCode", role.getRoleCode());
            map.put("roleName", role.getRoleName());
            map.put("description", role.getDescription());
            map.put("sort", role.getSort());
            map.put("status", role.getStatus());
            map.put("permissionIds", permIds);
            list.add(map);
        }
        return list;
    }

    /**
     * 权限列表（树形所需的全量扁平数据）
     */
    public List<Map<String, Object>> listPermissions() {
        List<SysPermission> perms = permissionMapper.selectList(new LambdaQueryWrapper<SysPermission>()
                .eq(SysPermission::getStatus, 1)
                .orderByAsc(SysPermission::getSort));
        List<Map<String, Object>> list = new ArrayList<>(perms.size());
        for (SysPermission p : perms) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", p.getId());
            map.put("permCode", p.getPermCode());
            map.put("permName", p.getPermName());
            map.put("permType", p.getPermType());
            map.put("parentId", p.getParentId());
            map.put("routePath", p.getRoutePath());
            map.put("sort", p.getSort());
            list.add(map);
        }
        return list;
    }

    /**
     * 配置角色权限（覆盖式）
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateRolePermissions(Long roleId, List<Long> permissionIds) {
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "角色不存在");
        }
        if (RoleCode.ADMIN.equals(role.getRoleCode())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "超级管理员权限不可修改");
        }
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getRoleId, roleId));
        if (permissionIds == null || permissionIds.isEmpty()) {
            return;
        }
        for (Long permId : permissionIds) {
            SysRolePermission rp = new SysRolePermission();
            rp.setRoleId(roleId);
            rp.setPermissionId(permId);
            rolePermissionMapper.insert(rp);
        }
        log.info("配置角色权限 roleId={} 权限数={}", roleId, permissionIds.size());
    }

    // ==================== 内部方法 ====================

    private List<UserVO> toVOList(List<SysUser> users) {
        if (users == null || users.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = users.stream().map(SysUser::getId).collect(Collectors.toSet());

        // 批量查用户角色
        List<SysUserRole> userRoles = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                .in(SysUserRole::getUserId, userIds));
        Set<Long> roleIds = userRoles.stream().map(SysUserRole::getRoleId).collect(Collectors.toSet());
        Map<Long, SysRole> roleMap = roleIds.isEmpty() ? Map.of()
                : roleMapper.selectByIds(roleIds).stream()
                .collect(Collectors.toMap(SysRole::getId, r -> r));

        Map<Long, List<String>> userRoleCodes = new HashMap<>();
        Map<Long, List<String>> userRoleNames = new HashMap<>();
        for (SysUserRole ur : userRoles) {
            SysRole role = roleMap.get(ur.getRoleId());
            if (role == null) {
                continue;
            }
            userRoleCodes.computeIfAbsent(ur.getUserId(), k -> new ArrayList<>()).add(role.getRoleCode());
            userRoleNames.computeIfAbsent(ur.getUserId(), k -> new ArrayList<>()).add(role.getRoleName());
        }

        List<UserVO> vos = new ArrayList<>(users.size());
        for (SysUser u : users) {
            UserVO vo = new UserVO();
            vo.setId(u.getId());
            vo.setUsername(u.getUsername());
            vo.setRealName(u.getRealName());
            vo.setStudentNo(u.getStudentNo());
            vo.setGender(u.getGender());
            vo.setPhone(u.getPhone());
            vo.setEmail(u.getEmail());
            vo.setAvatar(u.getAvatar());
            vo.setCollege(u.getCollege());
            vo.setMajor(u.getMajor());
            vo.setClassName(u.getClassName());
            vo.setStatus(u.getStatus());
            vo.setLastLoginTime(u.getLastLoginTime());
            vo.setCreateTime(u.getCreateTime());
            vo.setRoles(userRoleCodes.getOrDefault(u.getId(), List.of()));
            vo.setRoleNames(userRoleNames.getOrDefault(u.getId(), List.of()));
            vos.add(vo);
        }
        return vos;
    }
}
