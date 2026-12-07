package mx.edu.iunis.eats.dto;

import java.time.LocalDateTime;

public record RegistroPendiente(
        String userName,
        String passwordPlano,
        String emailInstitucional,
        String codigoOtp,
        LocalDateTime expiracion
) {}