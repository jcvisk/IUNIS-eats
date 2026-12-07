
package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.domain.DetallePedido;
import mx.edu.iunis.eats.domain.Notificacion;
import mx.edu.iunis.eats.domain.Pedido;
import mx.edu.iunis.eats.domain.Platillo;
import mx.edu.iunis.eats.domain.Combo;
import mx.edu.iunis.eats.domain.PedidoEstadoEvent;

import mx.edu.iunis.eats.repository.DetallePedidoRepository;
import mx.edu.iunis.eats.repository.NotificacionRepository;
import mx.edu.iunis.eats.repository.PedidoRepository;

import mx.edu.iunis.eats.service.PlatilloService;
import mx.edu.iunis.eats.service.ComboService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/pedidos")
public class AdminPedidoController {

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private DetallePedidoRepository detallePedidoRepository;

    @Autowired
    private PlatilloService platilloService;

    @Autowired
    private ComboService comboService;

    @Autowired
    private NotificacionRepository notificacionRepository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @GetMapping
    public String listarPedidos(
            @RequestParam(name = "idPedido", required = false) Long idPedido,
            Model model) {

        model.addAttribute("pageTitle", "Pedidos");
        model.addAttribute("breadcrumb", "Pedidos / Recepción de comandas");
        model.addAttribute("pantallaActual", "pedidos");

        List<Pedido> pedidos =
                pedidoRepository.findAllByOrderByFechaHoraDesc();

        model.addAttribute("pedidos", pedidos);

        Pedido seleccionado = null;

        if (idPedido != null) {
            seleccionado = pedidoRepository.findById(idPedido).orElse(null);
        } else if (!pedidos.isEmpty()) {
            seleccionado = pedidos.get(0);
        }

        model.addAttribute("pedidoSeleccionado", seleccionado);

        if (seleccionado != null) {

            List<DetallePedido> detalles =
                    detallePedidoRepository.findByIdPedido(seleccionado.getId());

            List<Map<String, Object>> detallesView = new ArrayList<>();

            for (DetallePedido d : detalles) {

                String nombre;

                if (d.getIdCombo() != null) {

                    Combo combo = comboService
                            .obtenerPorId(d.getIdCombo())
                            .orElse(null);

                    nombre = (combo != null)
                            ? combo.getNombre()
                            : "Combo desconocido";

                } else {

                    Platillo platillo = platilloService
                            .obtenerPorId(d.getIdPlatillo())
                            .orElse(null);

                    nombre = (platillo != null)
                            ? platillo.getNombre()
                            : "Platillo desconocido";
                }

                Map<String, Object> item = new HashMap<>();

                item.put("nombre", nombre);
                item.put("cantidad", d.getCantidad());

                BigDecimal subtotal = d.getPrecioAplicado()
                        .multiply(new BigDecimal(d.getCantidad()));

                item.put("subtotal", subtotal);

                detallesView.add(item);
            }

            model.addAttribute("detalles", detallesView);
        }

        return "admin/pedidos";
    }

    @PostMapping("/cambiar-estado/{id}")
    @Transactional
    public String cambiarEstado(
            @PathVariable Long id,
            @RequestParam String nuevoEstado,
            RedirectAttributes redirectAttributes) {

        try {

            Pedido pedido = pedidoRepository.findById(id).orElse(null);

            if (pedido == null) {

                redirectAttributes.addFlashAttribute(
                        "errorMessage",
                        "No se encontró el pedido."
                );

                return "redirect:/admin/pedidos";
            }

            // Un pedido entregado no puede modificarse.
            if ("ENTREGADO".equalsIgnoreCase(pedido.getEstado())) {

                redirectAttributes.addFlashAttribute(
                        "errorMessage",
                        "No se puede modificar un pedido que ya fue entregado."
                );

                return "redirect:/admin/pedidos?idPedido=" + id;
            }

            if (nuevoEstado == null || nuevoEstado.isBlank()) {

                redirectAttributes.addFlashAttribute(
                        "errorMessage",
                        "Debes seleccionar un estado válido."
                );

                return "redirect:/admin/pedidos?idPedido=" + id;
            }

            // Actualizar estado.
            pedido.setEstado(nuevoEstado);
            pedidoRepository.save(pedido);

            // Crear notificación para el estudiante.
            Notificacion noti = new Notificacion();

            noti.setIdUsuario(pedido.getIdUsuario());
            noti.setIdPedido(pedido.getId());
            noti.setTipo("ESTADO");

            noti.setMensaje(
                    "Tu pedido #" + pedido.getId()
                            + " ha cambiado al estado: " + nuevoEstado
            );

            noti.setFechaHora(LocalDateTime.now());
            noti.setLeida(false);

            notificacionRepository.save(noti);

            // Publicar evento para el sistema de notificaciones push.
            eventPublisher.publishEvent(
                    new PedidoEstadoEvent(
                            pedido.getId(),
                            pedido.getIdUsuario(),
                            nuevoEstado
                    )
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "El estado del pedido se actualizó correctamente."
            );

        } catch (Exception e) {

            // Si falla la operación, revertir los cambios de la transacción.
            TransactionAspectSupport
                    .currentTransactionStatus()
                    .setRollbackOnly();

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "No fue posible actualizar el estado del pedido."
            );
        }

        return "redirect:/admin/pedidos?idPedido=" + id;
    }
}
