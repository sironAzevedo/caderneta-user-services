package br.com.user.service;

import br.com.user.models.dtos.AdminUserResponseDTO;
import com.br.azevedo.model.enums.PerfilEnum;
import com.br.azevedo.model.enums.UserStatusEnum;

import java.util.List;

public interface IUserAdminService {

    List<AdminUserResponseDTO> listarUsuarios(String search, PerfilEnum role, UserStatusEnum status);

    List<PerfilEnum> listarRolesDisponiveis();

    AdminUserResponseDTO atualizarRoles(Long userId, List<PerfilEnum> perfis);

    AdminUserResponseDTO atualizarStatus(Long userId, UserStatusEnum status);
}
