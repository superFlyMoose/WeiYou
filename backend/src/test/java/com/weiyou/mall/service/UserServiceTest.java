package com.weiyou.mall.service;

import com.weiyou.mall.common.BizException;
import com.weiyou.mall.common.ResultCode;
import com.weiyou.mall.entity.User;
import com.weiyou.mall.module.infra.service.TokenService;
import com.weiyou.mall.module.user.mapper.UserMapper;
import com.weiyou.mall.module.user.service.UserService;
import com.weiyou.mall.security.CUserDetails;
import com.weiyou.mall.security.CUserDetailsServiceImpl;
import com.weiyou.mall.util.JwtUtil;
import com.weiyou.mall.util.MD5Util;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * UserService 单元测试，覆盖注册、登录（含旧 MD5 密码升级）和改密流程。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserServiceTest {

    @Mock
    private UserMapper userMapper;
    @Mock
    private JwtUtil jwtUtil;
    @Mock
    private TokenService tokenService;
    @Mock
    private CUserDetailsServiceImpl cUserDetailsService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private CUserDetails details;

    @InjectMocks
    private UserService userService;

    private static final String BCRYPT = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZd9qJ6jT8";
    private final Long USER_ID = 42L;

    @BeforeEach
    void setUp() {
        lenient().when(details.getUserId()).thenReturn(USER_ID);
        lenient().when(details.getRoleKeys()).thenReturn(List.of("USER"));
        lenient().when(details.getNickName()).thenReturn("nick");
        lenient().when(details.isAccountNonLocked()).thenReturn(true);
        lenient().when(details.isEnabled()).thenReturn(true);
        lenient().when(jwtUtil.createAccessToken(any(), any(), any(), any(), anyLong())).thenReturn("ACCESS");
        lenient().when(jwtUtil.getAccessExpire()).thenReturn(1800L);
        lenient().when(tokenService.getTokenVersion(any(), any())).thenReturn(0L);
        lenient().when(tokenService.createRefreshToken(any(), any(), any(), any())).thenReturn("REFRESH");
        lenient().when(passwordEncoder.encode(anyString())).thenReturn(BCRYPT);
        // 默认密码匹配成功；各「密码错误」用例再用更具体的 when(...).thenReturn(false) 覆盖
        lenient().when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);
    }

    private void stubLoadByLoginName(String loginName) {
        when(cUserDetailsService.loadByLoginName(loginName)).thenReturn(details);
    }

    // 注册

    @Test
    void registerEncodesPassword() {
        when(userMapper.selectByLoginName("alice")).thenReturn(null);

        userService.register("alice", "123456", "Alice");

        verify(passwordEncoder).encode("123456");
        verify(userMapper).insert((User) any());
    }

    @Test
    void registerDuplicateThrows() {
        when(userMapper.selectByLoginName("alice")).thenReturn(new User());

        BizException ex = assertThrows(BizException.class, () -> userService.register("alice", "123456", "Alice"));
        assertEquals(ResultCode.USER_EXIST.getCode(), ex.getCode());
        verify(userMapper, never()).insert((User) any());
    }

    // BCrypt 账户登录

    @Test
    void loginBcryptSuccess() {
        stubLoadByLoginName("alice");
        // 账户密码已是 BCrypt
        when(details.getPassword()).thenReturn(BCRYPT);
        when(passwordEncoder.matches("123456", BCRYPT)).thenReturn(true);

        Map<String, Object> map = userService.login("alice", "123456");

        assertEquals("ACCESS", map.get("accessToken"));
        assertEquals("REFRESH", map.get("refreshToken"));
        // 已是 BCrypt，无需重写密码
        verify(userMapper, never()).updateById((User) any());
    }

    @Test
    void loginBcryptWrongPassword() {
        stubLoadByLoginName("alice");
        when(details.getPassword()).thenReturn(BCRYPT);
        when(passwordEncoder.matches("wrong", BCRYPT)).thenReturn(false);

        BizException ex = assertThrows(BizException.class, () -> userService.login("alice", "wrong"));
        assertEquals(ResultCode.LOGIN_FAIL.getCode(), ex.getCode());
    }

    @Test
    void loginLockedUserThrowsUserDisabled() {
        stubLoadByLoginName("alice");
        when(details.isAccountNonLocked()).thenReturn(false);

        BizException ex = assertThrows(BizException.class,
                () -> userService.login("alice", "123456"));
        assertEquals(ResultCode.USER_DISABLED.getCode(), ex.getCode());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    // 旧 MD5 账户登录并升级为 BCrypt

    @Test
    void loginLegacyMd5MigratesToBcrypt() {
        stubLoadByLoginName("alice");
        // 历史 MD5 为 32 位十六进制串，无 $ 前缀
        String legacyMd5 = MD5Util.md5("123456");
        when(details.getPassword()).thenReturn(legacyMd5);
        User u = new User();
        u.setUserId(USER_ID);
        when(userMapper.selectById(USER_ID)).thenReturn(u);

        Map<String, Object> map = userService.login("alice", "123456");

        assertNotNull(map.get("accessToken"));
        // 用 BCrypt 重新编码并写回数据库
        verify(passwordEncoder).encode("123456");
        ArgumentCaptor<User> cap = ArgumentCaptor.forClass(User.class);
        verify(userMapper).updateById(cap.capture());
        assertTrue(cap.getValue().getPasswordMd5().startsWith("$2a$"));
    }

    @Test
    void loginLegacyMd5WrongPassword() {
        stubLoadByLoginName("alice");
        when(details.getPassword()).thenReturn(MD5Util.md5("123456"));

        BizException ex = assertThrows(BizException.class, () -> userService.login("alice", "wrong"));
        assertEquals(ResultCode.LOGIN_FAIL.getCode(), ex.getCode());
        verify(userMapper, never()).updateById((User) any());
    }

    // 改密

    @Test
    void updatePasswordReEncodesAndBumpsVersion() {
        User u = new User();
        u.setUserId(USER_ID);
        u.setPasswordMd5(BCRYPT);
        when(userMapper.selectById(USER_ID)).thenReturn(u);
        when(passwordEncoder.matches("old", BCRYPT)).thenReturn(true);

        userService.updatePassword(USER_ID, "old", "new");

        verify(passwordEncoder).encode("new");
        ArgumentCaptor<User> cap = ArgumentCaptor.forClass(User.class);
        verify(userMapper).updateById(cap.capture());
        // 新密码以 BCrypt 哈希落库
        assertTrue(cap.getValue().getPasswordMd5().startsWith("$2a$"));
        // 改密后令牌版本自增，旧令牌失效
        verify(tokenService).bumpTokenVersion("user", USER_ID);
    }

    @Test
    void updatePasswordWrongOldThrows() {
        User u = new User();
        u.setUserId(USER_ID);
        u.setPasswordMd5(BCRYPT);
        when(userMapper.selectById(USER_ID)).thenReturn(u);
        when(passwordEncoder.matches("bad", BCRYPT)).thenReturn(false);

        BizException ex = assertThrows(BizException.class, () -> userService.updatePassword(USER_ID, "bad", "new"));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), ex.getCode());
        verify(tokenService, never()).bumpTokenVersion(any(), any());
    }
}
