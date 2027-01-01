package br.com.user.models.dtos;

import com.br.azevedo.model.enums.PerfilEnum;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUserRolesDTO {

    @NotEmpty(message = "Informe ao menos um perfil para o usuário.")
    private List<PerfilEnum> perfis;
}
