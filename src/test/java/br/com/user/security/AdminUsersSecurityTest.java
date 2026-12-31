package br.com.user.security;

import br.com.user.controller.UserAdminController;
import br.com.user.controller.UserController;
import br.com.user.service.IUserAdminService;
import br.com.user.service.IUserService;
import com.br.azevedo.exception.AuthenticationException;
import com.br.azevedo.exception.AuthorizationException;
import com.br.azevedo.infra.cache.redis.repository.ICacheRepository;
import com.br.azevedo.model.dto.UserDTO;
import com.br.azevedo.model.enums.PerfilEnum;
import com.br.azevedo.model.enums.UserStatusEnum;
import com.br.azevedo.security.RequireRoles;
import com.br.azevedo.security.audit.SecurityAuditLogger;
import com.br.azevedo.security.interceptor.AuthorizationInterceptor;
import com.br.azevedo.security.models.jwt.AppEntity;
import com.br.azevedo.security.service.impl.AppTokenValidationStrategy;
import com.br.azevedo.security.service.impl.UserTokenValidationStrategy;
import com.br.azevedo.security.strategy.TokenValidatorFactory;
import com.br.azevedo.security.utils.SecurityMetadataResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.method.HandlerMethod;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUsersSecurityTest {

    @Mock private IUserAdminService userAdminService;
    @Mock private IUserService userService;
    @Mock private ApplicationContext applicationContext;
    @Mock private Environment environment;
    @Mock private TokenValidatorFactory tokenValidatorFactory;
    @Mock private ICacheRepository cacheRepository;
    @Mock private SecurityAuditLogger auditLogger;

    private SecurityMetadataResolver metadataResolver;
    private AuthorizationInterceptor interceptor;
    private HandlerMethod adminListarHandler;
    private HandlerMethod legacyFindAllHandler;

    @BeforeEach
    void setup() throws NoSuchMethodException {
        metadataResolver = new SecurityMetadataResolver();
        interceptor = new AuthorizationInterceptor(
                applicationContext,
                environment,
                tokenValidatorFactory,
                cacheRepository,
                metadataResolver,
                auditLogger
        );

        UserAdminController adminController = new UserAdminController(userAdminService);
        adminListarHandler = new HandlerMethod(
                adminController,
                UserAdminController.class.getMethod("listarUsuarios", String.class, PerfilEnum.class, UserStatusEnum.class)
        );

        UserController userController = new UserController(userService);
        legacyFindAllHandler = new HandlerMethod(
                userController,
                UserController.class.getMethod("findAll")
        );
    }

    private MockHttpServletRequest req(String uri, String auth) {
        MockHttpServletRequest r = new MockHttpServletRequest("GET", uri);
        r.addHeader("transactionid", UUID.randomUUID().toString());
        if (auth != null) {
            r.addHeader("Authorization", auth);
        }
        return r;
    }

    private UserTokenValidationStrategy userStrategy(Long id, String email, List<PerfilEnum> perfis) {
        UserDTO dto = new UserDTO();
        dto.setId(id);
        dto.setEmail(email);
        dto.setPerfis(perfis);
        UserTokenValidationStrategy s = new UserTokenValidationStrategy();
        s.setObject(dto);
        return s;
    }

    private AppTokenValidationStrategy appStrategy() {
        AppEntity app = new AppEntity();
        ReflectionTestUtils.setField(app, "clientId", "automacao-resgate-fatura");
        ReflectionTestUtils.setField(app, "perfis", List.of(PerfilEnum.ROLE_APPLICATION));
        ReflectionTestUtils.setField(app, "scopes", "read write");
        ReflectionTestUtils.setField(app, "origen", "https://auth.example.com/realms/managementHubServices");
        AppTokenValidationStrategy s = new AppTokenValidationStrategy();
        s.setObject(app);
        return s;
    }

    @Test
    @DisplayName("UserAdminController deve estar protegido com @AdminOnly (allowApplication=false)")
    void userAdminControllerDeveSerAdminOnly() {
        RequireRoles resolved = metadataResolver.getRequiredRoles(adminListarHandler);
        assertNotNull(resolved);
        assertArrayEquals(new PerfilEnum[]{PerfilEnum.ROLE_ADMIN}, resolved.value());
        assertFalse(resolved.allowApplication());
    }

    @Test
    @DisplayName("/v1/admin/users sem token -> bloqueia com 401")
    void adminUsersSemTokenBloqueia() {
        assertThrows(AuthenticationException.class, () ->
                interceptor.preHandle(req("/v1/admin/users", null), new MockHttpServletResponse(), adminListarHandler));
    }

    @Test
    @DisplayName("/v1/admin/users com ROLE_USER -> bloqueia com 403")
    void adminUsersComUserComumBloqueia() {
        when(tokenValidatorFactory.getStrategy("Bearer user"))
                .thenReturn(userStrategy(2L, "user@test.com", List.of(PerfilEnum.ROLE_USER)));

        assertThrows(AuthorizationException.class, () ->
                interceptor.preHandle(req("/v1/admin/users", "Bearer user"), new MockHttpServletResponse(), adminListarHandler));
    }

    @Test
    @DisplayName("/v1/admin/users com ROLE_APPLICATION (automacao-resgate-fatura) -> bloqueia com 403")
    void adminUsersComAppTokenBloqueia() {
        when(tokenValidatorFactory.getStrategy("Bearer app")).thenReturn(appStrategy());

        assertThrows(AuthorizationException.class, () ->
                interceptor.preHandle(req("/v1/admin/users", "Bearer app"), new MockHttpServletResponse(), adminListarHandler));
    }

    @Test
    @DisplayName("/v1/admin/users com ROLE_ADMIN -> permite acesso")
    void adminUsersComAdminPermite() {
        when(tokenValidatorFactory.getStrategy("Bearer admin"))
                .thenReturn(userStrategy(1L, "admin@test.com", List.of(PerfilEnum.ROLE_ADMIN)));

        assertTrue(interceptor.preHandle(req("/v1/admin/users", "Bearer admin"), new MockHttpServletResponse(), adminListarHandler));
    }

    @Test
    @DisplayName("GET /v1/user (findAll) deve continuar permitindo ROLE_APPLICATION para automacao-resgate-fatura e bloqueando ROLE_USER")
    void legacyFindAllMantemCompatibilidadeComAutomacaoEBloqueiaUserComum() {
        when(tokenValidatorFactory.getStrategy("Bearer app")).thenReturn(appStrategy());
        assertTrue(interceptor.preHandle(req("/v1/user", "Bearer app"), new MockHttpServletResponse(), legacyFindAllHandler));

        when(tokenValidatorFactory.getStrategy("Bearer user"))
                .thenReturn(userStrategy(2L, "user@test.com", List.of(PerfilEnum.ROLE_USER)));
        assertThrows(AuthorizationException.class, () ->
                interceptor.preHandle(req("/v1/user", "Bearer user"), new MockHttpServletResponse(), legacyFindAllHandler));
    }
}
