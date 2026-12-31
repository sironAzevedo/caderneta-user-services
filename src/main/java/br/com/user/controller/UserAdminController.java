package br.com.user.controller;

import br.com.user.models.dtos.AdminUserResponseDTO;
import br.com.user.models.dtos.UpdateUserRolesDTO;
import br.com.user.models.dtos.UpdateUserStatusDTO;
import br.com.user.service.IUserAdminService;
import com.br.azevedo.infra.log.method.MethodLoggable;
import com.br.azevedo.model.enums.PerfilEnum;
import com.br.azevedo.model.enums.UserStatusEnum;
import com.br.azevedo.security.AdminOnly;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@AdminOnly
@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/admin/users")
public class UserAdminController {

    private final IUserAdminService userAdminService;

    @GetMapping
    @MethodLoggable
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Listar usuários do sistema (Admin)", tags = "Admin - Usuários")
    public List<AdminUserResponseDTO> listarUsuarios(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "role", required = false) PerfilEnum role,
            @RequestParam(value = "status", required = false) UserStatusEnum status
    ) {
        return userAdminService.listarUsuarios(search, role, status);
    }

    @GetMapping("/roles")
    @MethodLoggable
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Listar roles disponíveis no sistema (Admin)", tags = "Admin - Usuários")
    public List<PerfilEnum> listarRolesDisponiveis() {
        return userAdminService.listarRolesDisponiveis();
    }

    @PatchMapping("/{id}/roles")
    @MethodLoggable
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Atualizar roles de um usuário (Admin)", tags = "Admin - Usuários")
    public AdminUserResponseDTO atualizarRoles(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateUserRolesDTO dto
    ) {
        return userAdminService.atualizarRoles(id, dto.getPerfis());
    }

    @PatchMapping("/{id}/status")
    @MethodLoggable
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Atualizar status de um usuário (Admin)", tags = "Admin - Usuários")
    public AdminUserResponseDTO atualizarStatus(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateUserStatusDTO dto
    ) {
        return userAdminService.atualizarStatus(id, dto.getStatus());
    }
}
