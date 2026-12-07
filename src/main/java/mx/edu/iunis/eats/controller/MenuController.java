package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.domain.*;
import mx.edu.iunis.eats.repository.DetallePedidoRepository;
import mx.edu.iunis.eats.repository.NotificacionRepository;
import mx.edu.iunis.eats.repository.PedidoRepository;
import mx.edu.iunis.eats.repository.UserRepository;
import mx.edu.iunis.eats.service.PlatilloService;
import mx.edu.iunis.eats.service.ComboService;
import mx.edu.iunis.eats.service.MenuService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import jakarta.servlet.http.HttpSession;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;

@Controller
public class MenuController {

    @Autowired
    private ComboService comboService;

    @Autowired
    private PlatilloService platilloService;

    @Autowired
    private MenuService menuService;

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private DetallePedidoRepository detallePedidoRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificacionRepository notificacionRepository;

    @GetMapping("/menu")
    public String showMenu(Model model, HttpSession session) {

        LocalDate fechaHoy = LocalDate.now();

        model.addAttribute("appName", "IUNIS Eats");

        // ==============================
        // MENÚ DE DESAYUNO
        // ==============================

        model.addAttribute(
                "platillosDesayuno",
                menuService.obtenerPlatillosPublicados(
                        fechaHoy,
                        "DESAYUNO"
                )
        );

        model.addAttribute(
                "combosDesayuno",
                menuService.obtenerCombosPublicados(
                        fechaHoy,
                        "DESAYUNO"
                )
        );

        model.addAttribute(
                "pedidosDesayunoHabilitados",
                menuService.pedidosHabilitados(
                        fechaHoy,
                        "DESAYUNO"
                )
        );

        // ==============================
        // MENÚ DE ALMUERZO
        // ==============================

        model.addAttribute(
                "platillosAlmuerzo",
                menuService.obtenerPlatillosPublicados(
                        fechaHoy,
                        "ALMUERZO"
                )
        );

        model.addAttribute(
                "combosAlmuerzo",
                menuService.obtenerCombosPublicados(
                        fechaHoy,
                        "ALMUERZO"
                )
        );

        model.addAttribute(
                "pedidosAlmuerzoHabilitados",
                menuService.pedidosHabilitados(
                        fechaHoy,
                        "ALMUERZO"
                )
        );

        // Recuperar el carrito de la sesión
        @SuppressWarnings("unchecked")
        List<CarritoItem> carrito =
                (List<CarritoItem>) session.getAttribute("carrito");

        // Calcular cantidad y total
        int cantidadCarrito = 0;
        BigDecimal totalCarrito = BigDecimal.ZERO;

        if (carrito != null) {
            cantidadCarrito = carrito.stream()
                    .mapToInt(CarritoItem::getCantidad)
                    .sum();

            totalCarrito = carrito.stream()
                    .map(CarritoItem::getSubtotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        model.addAttribute("cantidadCarrito", cantidadCarrito);
        model.addAttribute("totalCarrito", totalCarrito);

        return "estudiante/menu";
    }

    // Método auxiliar para obtener el usuario autenticado
    private User getUsuarioLogueado(Authentication authentication) {

        if (authentication == null) {
            return null;
        }

        return userRepository
                .findByUserName(authentication.getName())
                .orElse(null);
    }

    @GetMapping("/mis-pedidos")
    public String misPedidos(
            Model model,
            Authentication authentication) {

        User usuario = getUsuarioLogueado(authentication);

        if (usuario == null) {
            return "redirect:/login";
        }

        // Consulta directa a la BD
        List<Pedido> misPedidos =
                pedidoRepository.findByIdUsuarioOrderByFechaHoraDesc(
                        usuario.getId()
                );

        Map<Long, List<Map<String, Object>>> detallesPorPedido =
                new HashMap<>();

        for (Pedido pedido : misPedidos) {

            List<DetallePedido> detalles =
                    detallePedidoRepository.findByIdPedido(pedido.getId());

            List<Map<String, Object>> listaItems = new ArrayList<>();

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

                item.put(
                        "subtotal",
                        d.getPrecioAplicado().multiply(
                                new BigDecimal(d.getCantidad())
                        )
                );

                listaItems.add(item);
            }

            detallesPorPedido.put(pedido.getId(), listaItems);
        }

        model.addAttribute("pageTitle", "Mis pedidos");
        model.addAttribute("pedidos", misPedidos);
        model.addAttribute("detallesPorPedido", detallesPorPedido);
        model.addAttribute("mostrarBanner", false);

        return "estudiante/mis-pedidos";
    }

    @GetMapping("/notificaciones")
    public String notificaciones(
            Model model,
            Authentication authentication) {

        User usuario = getUsuarioLogueado(authentication);

        if (usuario == null) {
            return "redirect:/login";
        }

        List<Notificacion> notis =
                notificacionRepository
                        .findByIdUsuarioOrderByFechaHoraDesc(usuario.getId());

        model.addAttribute("notificaciones", notis);
        model.addAttribute("pageTitle", "Notificaciones");

        return "estudiante/notificaciones";
    }
}
