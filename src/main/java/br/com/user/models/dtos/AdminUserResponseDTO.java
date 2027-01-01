package br.com.user.models.dtos;

import com.br.azevedo.model.enums.PerfilEnum;
import com.br.azevedo.model.enums.SistemaEnum;
import com.br.azevedo.model.enums.UserStatusEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserResponseDTO {
    private Long id;
    private String name;
    private String email;
    private String provider;
    private UserStatusEnum status;
    private LocalDate createdAt;
    private LocalDate updatedAt;
    private List<PerfilEnum> perfis;
    private Set<SistemaEnum> sistemas;
    private String photo;
    private Boolean termsAgreed;
}
