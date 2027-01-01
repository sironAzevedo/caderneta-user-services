package br.com.user.service.impl;

import br.com.user.model.Role;
import br.com.user.model.User;
import br.com.user.models.dtos.AdminUserResponseDTO;
import br.com.user.repository.IRoleRepository;
import br.com.user.repository.IUserRepository;
import br.com.user.service.IUserAdminService;
import com.br.azevedo.exception.BusinessException;
import com.br.azevedo.exception.NotFoundException;
import com.br.azevedo.model.enums.PerfilEnum;
import com.br.azevedo.model.enums.UserStatusEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserAdminServiceImpl implements IUserAdminService {

    private static final int MAX_SEARCH_LENGTH = 100;

    private final IUserRepository userRepository;
    private final IRoleRepository roleRepository;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional(readOnly = true)
    public List<AdminUserResponseDTO> listarUsuarios(String search, PerfilEnum role, UserStatusEnum status) {
        String term = normalizeSearch(search);

        return userRepository.findAll().stream()
                .filter(u -> status == null || u.getStatus() == status)
                .filter(u -> role == null || hasRole(u, role))
                .filter(u -> term == null
                        || StringUtils.defaultString(u.getName()).toLowerCase(Locale.ROOT).contains(term)
                        || StringUtils.defaultString(u.getEmail()).toLowerCase(Locale.ROOT).contains(term))
                .sorted(Comparator.comparing(u -> StringUtils.defaultString(u.getName()).toLowerCase(Locale.ROOT)))
                .map(this::toAdminResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PerfilEnum> listarRolesDisponiveis() {
        return Arrays.asList(PerfilEnum.values());
    }

    @Override
    @Transactional
    public AdminUserResponseDTO atualizarRoles(Long userId, List<PerfilEnum> perfis) {
        validarUserId(userId);
        if (perfis == null || perfis.isEmpty()) {
            throw new BusinessException("Informe ao menos um perfil para o usuário.");
        }

        Set<PerfilEnum> uniquePerfis = new LinkedHashSet<>();
        for (PerfilEnum perfil : perfis) {
            if (perfil != null) {
                uniquePerfis.add(perfil);
            }
        }
        if (uniquePerfis.isEmpty()) {
            throw new BusinessException("Informe ao menos um perfil válido para o usuário.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Usuário não encontrado: " + userId));

        boolean removendoAdmin = hasRole(user, PerfilEnum.ROLE_ADMIN) && !uniquePerfis.contains(PerfilEnum.ROLE_ADMIN);
        if (removendoAdmin && !existeOutroAdminAtivo(user.getId())) {
            throw new BusinessException("Não é possível remover ROLE_ADMIN do último administrador ativo do sistema.");
        }

        List<Role> novasRoles = new ArrayList<>();
        for (PerfilEnum perfil : uniquePerfis) {
            Role roleEntity = roleRepository.findById(perfil).orElseGet(() -> {
                Role created = new Role();
                created.setName(perfil);
                return roleRepository.save(created);
            });
            novasRoles.add(roleEntity);
        }

        user.setRoles(novasRoles);
        user.setUpdatedAt(LocalDate.now());
        User saved = userRepository.save(user);
        events.publishEvent(new UserCache.Changed(saved.getId(), saved.getEmail()));

        log.info("Roles atualizadas por admin: userId={} email={} perfis={}",
                saved.getId(), saved.getEmail(), uniquePerfis);
        return toAdminResponse(saved);
    }

    @Override
    @Transactional
    public AdminUserResponseDTO atualizarStatus(Long userId, UserStatusEnum status) {
        validarUserId(userId);
        if (status == null) {
            throw new BusinessException("Informe o novo status do usuário.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Usuário não encontrado: " + userId));

        boolean desativandoAdmin = hasRole(user, PerfilEnum.ROLE_ADMIN)
                && user.getStatus() == UserStatusEnum.ACTIVE
                && status != UserStatusEnum.ACTIVE;
        if (desativandoAdmin && !existeOutroAdminAtivo(user.getId())) {
            throw new BusinessException("Não é possível desativar o último administrador ativo do sistema.");
        }

        user.setStatus(status);
        user.setUpdatedAt(LocalDate.now());
        User saved = userRepository.save(user);
        events.publishEvent(new UserCache.Changed(saved.getId(), saved.getEmail()));

        log.info("Status atualizado por admin: userId={} email={} status={}",
                saved.getId(), saved.getEmail(), status);
        return toAdminResponse(saved);
    }

    private String normalizeSearch(String search) {
        if (StringUtils.isBlank(search)) {
            return null;
        }
        String trimmed = search.trim();
        if (trimmed.length() > MAX_SEARCH_LENGTH) {
            throw new BusinessException("Termo de busca deve ter no máximo " + MAX_SEARCH_LENGTH + " caracteres.");
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private void validarUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("ID do usuário inválido.");
        }
    }

    private boolean hasRole(User user, PerfilEnum perfil) {
        return user.getRoles() != null && user.getRoles().stream()
                .anyMatch(r -> r != null && r.getName() == perfil);
    }

    private boolean existeOutroAdminAtivo(Long excludedUserId) {
        return userRepository.findAll().stream()
                .anyMatch(u -> !u.getId().equals(excludedUserId)
                        && u.getStatus() == UserStatusEnum.ACTIVE
                        && hasRole(u, PerfilEnum.ROLE_ADMIN));
    }

    private AdminUserResponseDTO toAdminResponse(User entity) {
        List<PerfilEnum> perfis = entity.getRoles() == null
                ? Collections.emptyList()
                : entity.getRoles().stream().map(Role::getName).toList();
        return AdminUserResponseDTO.builder()
                .id(entity.getId())
                .name(entity.getName())
                .email(entity.getEmail())
                .provider(entity.getProvider())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .perfis(perfis)
                .sistemas(entity.getSistemas() == null ? Collections.emptySet() : new HashSet<>(entity.getSistemas()))
                .photo(entity.getPhoto())
                .termsAgreed(entity.getTermsAgreed())
                .build();
    }
}
