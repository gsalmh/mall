package com.mall.api.security;

import com.mall.common.exception.BizException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthInterceptorTest {

    static class DemoController {
        public void userApi() {
        }

        @RequireAdmin
        public void adminApi() {
        }
    }

    private final JwtUtil jwtUtil = new JwtUtil("mall-mvp-jwt-secret-key-please-change-in-production-2026", 7);
    private final AuthInterceptor interceptor = new AuthInterceptor(jwtUtil);

    @AfterEach
    void cleanup() {
        LoginUser.clear();
    }

    private HandlerMethod method(String name) throws NoSuchMethodException {
        return new HandlerMethod(new DemoController(), DemoController.class.getMethod(name));
    }

    @Test
    void missingTokenReturns401() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        BizException e = assertThrows(BizException.class,
                () -> interceptor.preHandle(req, new MockHttpServletResponse(), method("userApi")));
        assertEquals(401, e.getCode());
    }

    @Test
    void invalidTokenReturns401() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer bad.token.value");
        BizException e = assertThrows(BizException.class,
                () -> interceptor.preHandle(req, new MockHttpServletResponse(), method("userApi")));
        assertEquals(401, e.getCode());
    }

    @Test
    void validUserTokenPassesAndSetsLoginUser() throws Exception {
        String token = jwtUtil.generateToken(7L, "user1", "USER");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer " + token);
        boolean pass = interceptor.preHandle(req, new MockHttpServletResponse(), method("userApi"));
        assertTrue(pass);
        assertNotNull(LoginUser.get());
        assertEquals(7L, LoginUser.currentUserId());
    }

    @Test
    void normalUserCannotAccessAdminApi() throws Exception {
        String token = jwtUtil.generateToken(7L, "user1", "USER");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer " + token);
        BizException e = assertThrows(BizException.class,
                () -> interceptor.preHandle(req, new MockHttpServletResponse(), method("adminApi")));
        assertEquals(403, e.getCode());
    }

    @Test
    void adminCanAccessAdminApi() throws Exception {
        String token = jwtUtil.generateToken(1L, "admin", "ADMIN");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer " + token);
        assertTrue(interceptor.preHandle(req, new MockHttpServletResponse(), method("adminApi")));
    }
}
