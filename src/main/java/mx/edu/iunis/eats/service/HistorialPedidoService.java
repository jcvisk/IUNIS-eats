
package mx.edu.iunis.eats.service;

import tools.jackson.databind.json.JsonMapper;

import mx.edu.iunis.eats.domain.DetallePedido;
import mx.edu.iunis.eats.domain.HistorialPedido;
import mx.edu.iunis.eats.domain.Pedido;
import mx.edu.iunis.eats.repository.DetallePedidoRepository;
import mx.edu.iunis.eats.repository.HistorialPedidoRepository;
import mx.edu.iunis.eats.security.CustomUserDetails;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class HistorialPedidoService {

    private final HistorialPedidoRepository historialRepository;
    private final DetallePedidoRepository detalleRepository;
    private final JsonMapper jsonMapper;

    public HistorialPedidoService(
            HistorialPedidoRepository historialRepository,
            DetallePedidoRepository detalleRepository,
            JsonMapper jsonMapper) {

        this.historialRepository = historialRepository;
        this.detalleRepository = detalleRepository;
        this.jsonMapper = jsonMapper;
    }

    @Transactional
    public void registrarCreacion(Pedido pedido) {

        if (pedido == null || pedido.getId() == null) {
            throw new IllegalArgumentException(
                    "No se puede registrar la auditoría: el pedido no es válido.");
        }

        Authentication authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal()
                instanceof CustomUserDetails actor)) {

            throw new IllegalStateException(
                    "No se pudo identificar al usuario que creó el pedido.");
        }

        List<DetallePedido> detalles =
                detalleRepository.findByIdPedido(pedido.getId());

        if (detalles == null || detalles.isEmpty()) {
            throw new IllegalStateException(
                    "No se puede registrar el pedido sin sus detalles.");
        }

        List<Map<String, Object>> productos = detalles.stream()
                .map(detalle -> {
                    Map<String, Object> producto = new LinkedHashMap<>();

                    producto.put("idPlatillo", detalle.getIdPlatillo());
                    producto.put("idCombo", detalle.getIdCombo());
                    producto.put("cantidad", detalle.getCantidad());
                    producto.put("precioAplicado", detalle.getPrecioAplicado());

                    return producto;
                })
                .toList();

        HistorialPedido historial = new HistorialPedido();

        historial.setIdPedido(pedido.getId());
        historial.setIdUsuario(actor.getId());
        historial.setActorNombre(actor.getUsername());

        historial.setEstadoAnterior(null);
        historial.setEstadoNuevo(pedido.getEstado());
        historial.setTipoAccion("CREACION");
        historial.setFechaHora(LocalDateTime.now());

        historial.setMotivo("Creación del pedido por el estudiante.");

        historial.setCambiosAntes(null);
        historial.setCambiosDespues(
                jsonMapper.writeValueAsString(productos));

        historialRepository.save(historial);
    }
}
