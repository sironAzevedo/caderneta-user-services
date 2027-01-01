package br.com.user.models.dtos;

import com.br.azevedo.model.enums.UserStatusEnum;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUserStatusDTO {

    @NotNull(message = "Informe o novo status do usuário.")
    private UserStatusEnum status;
}
