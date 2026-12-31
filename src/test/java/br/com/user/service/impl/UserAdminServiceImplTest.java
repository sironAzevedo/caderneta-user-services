package br.com.user.service.impl;

import br.com.user.model.Role;
import br.com.user.model.User;
import br.com.user.repository.IRoleRepository;
import br.com.user.repository.IUserRepository;
import com.br.azevedo.exception.BusinessException;
import com.br.azevedo.model.enums.PerfilEnum;
import com.br.azevedo.model.enums.SistemaEnum;
import com.br.azevedo.model.enums.UserStatusEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceImplTest {

    @Mock private IUserRepository userRepository;
    @Mock private IRoleRepository roleRepository;
    @Mock private ApplicationEventPublisher events;

    private UserAdminServiceImpl service;

    @BeforeEach
    void setup() {
        service = new UserAdminServiceImpl(userRepository, roleRepository, events);
    }

    private Role role(PerfilEnum perfil) {
        Role r = new Role();
        r.setName(perfil);
        return r;
    }

    private User user(Long id, String name, String email, UserStatusEnum status, PerfilEnum... perfis) {
        return User.builder()
                .id(id)
                .name(name)
                .email(email)
                .status(status)
                .provider("LOCAL")
                .roles(java.util.Arrays.stream(perfis).map(this::role).toList())
                .sistemas(Set.of(SistemaEnum.CADERNETA))
                .photo("avatar.png")
                .build();
    }

    @Test
    @DisplayName("Deve listar usuários aplicando filtros de busca, role e status")
    void deveListarUsuariosComFiltros() {
        User admin = user(1L, "Alice Admin", "alice@test.com", UserStatusEnum.ACTIVE, PerfilEnum.ROLE_ADMIN);
        User comum = user(2L, "Bruno Comum", "bruno@test.com", UserStatusEnum.INACTIVE, PerfilEnum.ROLE_USER);
        when(userRepository.findAll()).thenReturn(List.of(admin, comum));

        var res = service.listarUsuarios("alice", PerfilEnum.ROLE_ADMIN, UserStatusEnum.ACTIVE);

        assertEquals(1, res.size());
        assertEquals("alice@test.com", res.get(0).getEmail());
        assertEquals(List.of(PerfilEnum.ROLE_ADMIN), res.get(0).getPerfis());
    }

    @Test
    @DisplayName("Deve rejeitar busca maior que 100 caracteres (OWASP API4)")
    void deveRejeitarBuscaGigante() {
        assertThrows(BusinessException.class, () -> service.listarUsuarios("a".repeat(101), null, null));
    }

    @Test
    @DisplayName("Deve atualizar roles de usuário comum e invalidar cache")
    void deveAtualizarRolesComSucesso() {
        User comum = user(2L, "Bruno", "bruno@test.com", UserStatusEnum.ACTIVE, PerfilEnum.ROLE_USER);
        when(userRepository.findById(2L)).thenReturn(Optional.of(comum));
        when(roleRepository.findById(PerfilEnum.ROLE_USER)).thenReturn(Optional.of(role(PerfilEnum.ROLE_USER)));
        when(roleRepository.findById(PerfilEnum.ROLE_ADMIN)).thenReturn(Optional.of(role(PerfilEnum.ROLE_ADMIN)));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = service.atualizarRoles(2L, List.of(PerfilEnum.ROLE_USER, PerfilEnum.ROLE_ADMIN));

        assertTrue(res.getPerfis().contains(PerfilEnum.ROLE_ADMIN));
        assertTrue(res.getPerfis().contains(PerfilEnum.ROLE_USER));
        verify(events).publishEvent(any(UserCache.Changed.class));
    }

    @Test
    @DisplayName("Anti-lockout: não permite remover ROLE_ADMIN do último administrador ativo")
    void deveBloquearRemocaoUltimoAdmin() {
        User onlyAdmin = user(1L, "Unico Admin", "admin@test.com", UserStatusEnum.ACTIVE, PerfilEnum.ROLE_ADMIN);
        when(userRepository.findById(1L)).thenReturn(Optional.of(onlyAdmin));
        when(userRepository.findAll()).thenReturn(List.of(onlyAdmin));

        assertThrows(BusinessException.class, () ->
                service.atualizarRoles(1L, List.of(PerfilEnum.ROLE_USER)));
    }

    @Test
    @DisplayName("Anti-lockout: não permite desativar o último administrador ativo")
    void deveBloquearDesativacaoUltimoAdmin() {
        User onlyAdmin = user(1L, "Unico Admin", "admin@test.com", UserStatusEnum.ACTIVE, PerfilEnum.ROLE_ADMIN);
        when(userRepository.findById(1L)).thenReturn(Optional.of(onlyAdmin));
        when(userRepository.findAll()).thenReturn(List.of(onlyAdmin));

        assertThrows(BusinessException.class, () ->
                service.atualizarStatus(1L, UserStatusEnum.INACTIVE));
    }

    @Test
    @DisplayName("Deve desativar usuário comum e invalidar cache")
    void deveDesativarUsuarioComum() {
        User comum = user(2L, "Bruno", "bruno@test.com", UserStatusEnum.ACTIVE, PerfilEnum.ROLE_USER);
        when(userRepository.findById(2L)).thenReturn(Optional.of(comum));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = service.atualizarStatus(2L, UserStatusEnum.INACTIVE);

        assertEquals(UserStatusEnum.INACTIVE, res.getStatus());
        verify(events).publishEvent(any(UserCache.Changed.class));
    }
}
