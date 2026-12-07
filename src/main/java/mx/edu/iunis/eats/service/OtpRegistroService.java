package mx.edu.iunis.eats.service;

import mx.edu.iunis.eats.dto.RegistroPendiente;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OtpRegistroService {

    private final Map<String, RegistroPendiente> pendientes = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public String crearRegistroTemporal(String userName, String passwordPlano, String emailInstitucional) {
        pendientes.entrySet().removeIf(entry -> LocalDateTime.now().isAfter(entry.getValue().expiracion()));

        String correoNormalizado = emailInstitucional.toLowerCase().trim();
        String codigo = String.format("%06d", random.nextInt(1_000_000));

        RegistroPendiente registro = new RegistroPendiente(
                userName.trim(),
                passwordPlano,
                correoNormalizado,
                codigo,
                LocalDateTime.now().plusMinutes(15)
        );
        pendientes.put(correoNormalizado, registro);
        return codigo;
    }

    public RegistroPendiente validarYConsumirOtp(String emailInstitucional, String codigoIngresado) {
        if (emailInstitucional == null || codigoIngresado == null) {
            return null;
        }
        String correoNormalizado = emailInstitucional.toLowerCase().trim();
        RegistroPendiente registro = pendientes.get(correoNormalizado);

        if (registro == null || LocalDateTime.now().isAfter(registro.expiracion())) {
            pendientes.remove(correoNormalizado);
            return null;
        }
        if (!registro.codigoOtp().equals(codigoIngresado.trim())) {
            return null;
        }
        return pendientes.remove(correoNormalizado);
    }
}