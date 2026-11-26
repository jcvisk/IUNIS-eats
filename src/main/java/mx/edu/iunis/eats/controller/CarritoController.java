package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.domain.*;
import mx.edu.iunis.eats.repository.DetallePedidoRepository;
import mx.edu.iunis.eats.repository.PedidoRepository;
import mx.edu.iunis.eats.repository.UserRepository;
import mx.edu.iunis.eats.service.PlatilloService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mx.edu.iunis.eats.service.ComboService;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.transaction.annotation.Transactional;

@Controller
@RequestMapping("/carrito")
public class CarritoController {

    @Autowired
    private PlatilloService platilloService;

    @Autowired
    private ComboService comboService;

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private DetallePedidoRepository detallePedidoRepository;

    @Autowired
    private UserRepository userRepository;

    @SuppressWarnings("unchecked")
    private List<CarritoItem> getCarrito(HttpSession session) {
        List<CarritoItem> carrito = (List<CarritoItem>) session.getAttribute("carrito");
        if (carrito == null) {
            carrito = new ArrayList<>();
            session.setAttribute("carrito", carrito);
        }
        return carrito;
    }

    private Map<String, Object> crearRespuestaCarrito(
            List<CarritoItem> carrito,
            String tipo,
            Long id,
            boolean success,
            String mensaje) {

        CarritoItem actualizado = null;

        for (CarritoItem item : carrito) {
            if ("combo".equals(tipo)
                    && item.getIdCombo() != null
                    && item.getIdCombo().equals(id)) {
                actualizado = item;
                break;
            }

            if ("platillo".equals(tipo)
                    && item.getIdPlatillo() != null
                    && item.getIdPlatillo().equals(id)) {
                actualizado = item;
                break;
            }
        }

        BigDecimal total = carrito.stream()
                .map(CarritoItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int count = carrito.stream()
                .mapToInt(CarritoItem::getCantidad)
                .sum();

        Map<String, Object> response = new HashMap<>();
        response.put("success", success);
        response.put("count", count);
        response.put("total", total.doubleValue());
        response.put("cantidad", actualizado != null ? actualizado.getCantidad() : 0);
        response.put("subtotal", actualizado != null
                ? actualizado.getSubtotal().doubleValue() : 0);
        response.put("eliminado", actualizado == null);
        response.put("mensaje", mensaje);

        return response;
    }

    private boolean componentesDisponibles(Long idCombo) {

        List<ComboPlatillo> componentes =
                comboService.obtenerComponentes(idCombo);

        if (componentes == null || componentes.isEmpty()) {
            return false;
        }

        for (ComboPlatillo componente : componentes) {

            Platillo platillo = platilloService
                    .obtenerPorId(componente.getIdPlatillo())
                    .orElse(null);

            if (platillo == null ||
                    !Boolean.TRUE.equals(platillo.getDisponibilidad())) {
                return false;
            }
        }

        return true;
    }

    @GetMapping
    public String verCarrito(HttpSession session, Model model) {
        List<CarritoItem> carrito = getCarrito(session);
        BigDecimal total = carrito.stream().map(CarritoItem::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        model.addAttribute("carrito", carrito);
        model.addAttribute("total", total);
        model.addAttribute("pageTitle", "Tu pedido");
        return "estudiante/carrito";
    }

    @PostMapping("/agregar/{id}")
    public String agregar(@PathVariable Long id, HttpSession session) {

        if (id == null || id <= 0) {
            return "redirect:/menu";
        }

        Platillo platillo = platilloService.obtenerPorId(id).orElse(null);

        if (platillo == null ||
                !Boolean.TRUE.equals(platillo.getDisponibilidad())) {
            return "redirect:/menu";
        }

        List<CarritoItem> carrito = getCarrito(session);

        for (CarritoItem item : carrito) {
            if (id.equals(item.getIdPlatillo())) {

                if (item.getCantidad() >= 20) {
                    return "redirect:/menu";
                }

                item.setCantidad(item.getCantidad() + 1);
                return "redirect:/menu";
            }
        }

        carrito.add(new CarritoItem(
                platillo.getId(),
                platillo.getNombre(),
                new BigDecimal(platillo.getPrecio().toString()),
                1
        ));

        return "redirect:/menu";
    }

    @PostMapping("/agregar-combo/{id}")
    @ResponseBody
    public Map<String, Object> agregarCombo(
            @PathVariable Long id,
            HttpSession session) {

        Combo combo = comboService.obtenerPorId(id).orElse(null);
        boolean agregado = false;

        if (combo != null
                && Boolean.TRUE.equals(combo.getDisponibilidad())
                && componentesDisponibles(id)) {

            List<CarritoItem> carrito = getCarrito(session);
            boolean existe = false;

            for (CarritoItem item : carrito) {
                if (id.equals(item.getIdCombo())) {
                    if (item.getCantidad() >= 20) {
                        existe = true;
                        break;
                    }

                    item.setCantidad(item.getCantidad() + 1);
                    existe = true;
                    agregado = true;
                    break;
                }
            }

            if (!existe) {
                carrito.add(new CarritoItem(
                        combo.getNombre(),
                        combo.getPrecio(),
                        1,
                        combo.getId()
                ));
                agregado = true;
            }
        }

        List<CarritoItem> carritoFinal = getCarrito(session);

        BigDecimal total = carritoFinal.stream()
                .map(CarritoItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int count = carritoFinal.stream()
                .mapToInt(CarritoItem::getCantidad)
                .sum();

        Map<String, Object> response = new HashMap<>();
        response.put("success", agregado);
        response.put("count", count);
        response.put("total", total.doubleValue());

        return response;
    }

    // --- NUEVO MÉTODO PARA TIEMPO REAL (AJAX) ---
    @PostMapping("/agregar-ajax/{id}")
    @ResponseBody
    public Map<String, Object> agregarAjax(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);

        if (id == null || id <= 0) {
            return crearRespuestaCarrito(
                    carrito, "platillo", id, false,
                    "El identificador del platillo no es válido.");
        }

        Platillo platillo = platilloService.obtenerPorId(id).orElse(null);

        if (platillo == null ||
                !Boolean.TRUE.equals(platillo.getDisponibilidad())) {
            return crearRespuestaCarrito(
                    carrito, "platillo", id, false,
                    "El platillo no existe o no está disponible.");
        }

        for (CarritoItem item : carrito) {
            if (item.getIdPlatillo() != null
                    && item.getIdPlatillo().equals(id)) {

                if (item.getCantidad() >= 20) {
                    return crearRespuestaCarrito(
                            carrito, "platillo", id, false,
                            "No puedes agregar más de 20 unidades.");
                }

                item.setCantidad(item.getCantidad() + 1);

                return crearRespuestaCarrito(
                        carrito, "platillo", id, true, "");
            }
        }

        carrito.add(new CarritoItem(
                platillo.getId(),
                platillo.getNombre(),
                new BigDecimal(platillo.getPrecio().toString()),
                1
        ));

        return crearRespuestaCarrito(
                carrito, "platillo", id, true, "");
    }
    @PostMapping("/restar/{id}")
    @ResponseBody
    public Map<String, Object> restar(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);
        if (id == null || id <= 0) {
            return crearRespuestaCarrito(
                    carrito, "platillo", id, false,
                    "El identificador del platillo no es válido.");
        }
        boolean success = false;

        java.util.Iterator<CarritoItem> iterator = carrito.iterator();

        while (iterator.hasNext()) {
            CarritoItem item = iterator.next();

            if (item.getIdPlatillo() != null
                    && item.getIdPlatillo().equals(id)) {

                item.setCantidad(item.getCantidad() - 1);

                if (item.getCantidad() <= 0) {
                    iterator.remove();
                }

                success = true;
                break;
            }
        }

        return crearRespuestaCarrito(
                carrito, "platillo", id, success, "");
    }

    @PostMapping("/vaciar")
    public String vaciar(HttpSession session, RedirectAttributes redirectAttributes) {
        List<CarritoItem> carrito = getCarrito(session);

        if (carrito.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Tu carrito ya está vacío."
            );
        } else {
            carrito.clear();

            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Se vació el carrito correctamente."
            );
        }

        return "redirect:/carrito";
    }

    @PostMapping("/restar-combo/{id}")
    @ResponseBody
    public Map<String, Object> restarCombo(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);
        if (id == null || id <= 0) {
            return crearRespuestaCarrito(
                    carrito, "combo", id, false,
                    "El identificador del combo no es válido.");
        }
        boolean success = false;

        java.util.Iterator<CarritoItem> iterator = carrito.iterator();

        while (iterator.hasNext()) {
            CarritoItem item = iterator.next();

            if (item.getIdCombo() != null
                    && item.getIdCombo().equals(id)) {

                item.setCantidad(item.getCantidad() - 1);

                if (item.getCantidad() <= 0) {
                    iterator.remove();
                }

                success = true;
                break;
            }
        }

        return crearRespuestaCarrito(
                carrito, "combo", id, success, "");
    }

    @PostMapping("/aumentar/{id}")
    @ResponseBody
    public Map<String, Object> aumentar(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);
        if (id == null || id <= 0) {
            return crearRespuestaCarrito(
                    carrito, "platillo", id, false,
                    "El identificador del platillo no es válido.");
        }

        Platillo platillo = platilloService.obtenerPorId(id).orElse(null);

        if (platillo == null || !Boolean.TRUE.equals(platillo.getDisponibilidad())) {
            return crearRespuestaCarrito(
                    carrito, "platillo", id, false,
                    "El platillo ya no está disponible.");
        }

        for (CarritoItem item : carrito) {
            if (item.getIdPlatillo() != null
                    && item.getIdPlatillo().equals(id)) {

                if (item.getCantidad() >= 20) {
                    return crearRespuestaCarrito(
                            carrito, "platillo", id, false,
                            "No puedes agregar más de 20 unidades.");
                }

                item.setCantidad(item.getCantidad() + 1);

                return crearRespuestaCarrito(
                        carrito, "platillo", id, true, "");
            }
        }

        return crearRespuestaCarrito(
                carrito, "platillo", id, false,
                "No se encontró el platillo en tu carrito.");
    }

    @PostMapping("/aumentar-combo/{id}")
    @ResponseBody
    public Map<String, Object> aumentarCombo(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);
        if (id == null || id <= 0) {
            return crearRespuestaCarrito(
                    carrito, "combo", id, false,
                    "El identificador del combo no es válido.");
        }

        Combo combo = comboService.obtenerPorId(id).orElse(null);

        if (combo == null
                || !Boolean.TRUE.equals(combo.getDisponibilidad())
                || !componentesDisponibles(id)) {

            return crearRespuestaCarrito(
                    carrito, "combo", id, false,
                    "El combo o alguno de sus platillos ya no está disponible.");
        }

        for (CarritoItem item : carrito) {
            if (item.getIdCombo() != null
                    && item.getIdCombo().equals(id)) {

                if (item.getCantidad() >= 20) {
                    return crearRespuestaCarrito(
                            carrito, "combo", id, false,
                            "No puedes agregar más de 20 unidades.");
                }

                item.setCantidad(item.getCantidad() + 1);

                return crearRespuestaCarrito(
                        carrito, "combo", id, true, "");
            }
        }

        return crearRespuestaCarrito(
                carrito, "combo", id, false,
                "No se encontró el combo en tu carrito.");
    }

    @PostMapping("/confirmar")
    @Transactional
    public String confirmar(
            HttpSession session,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        List<CarritoItem> carrito = getCarrito(session);
        if (carrito.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Tu carrito está vacío. Agrega productos antes de confirmar."
            );
            return "redirect:/carrito";
        }
        // Verificar nuevamente la disponibilidad antes de crear el pedido.
        for (CarritoItem item : carrito) {
            if (item.getCantidad() < 1 || item.getCantidad() > 20) {
                redirectAttributes.addFlashAttribute(
                        "error",
                        "La cantidad de uno de los productos no es válida."
                );
                return "redirect:/carrito";
            }
        }
        for (CarritoItem item : carrito) {

            if (item.getIdCombo() != null) {

                Combo combo = comboService
                        .obtenerPorId(item.getIdCombo())
                        .orElse(null);

                if (combo == null
                        || !Boolean.TRUE.equals(combo.getDisponibilidad())
                        || !componentesDisponibles(item.getIdCombo())) {

                    redirectAttributes.addFlashAttribute(
                            "error",
                            "El combo \"" + item.getNombre()
                                    + "\" o alguno de sus platillos ya no está disponible."
                    );

                    return "redirect:/carrito";
                }

            } else if (item.getIdPlatillo() != null) {

                Platillo platillo = platilloService
                        .obtenerPorId(item.getIdPlatillo())
                        .orElse(null);

                if (platillo == null
                        || !Boolean.TRUE.equals(platillo.getDisponibilidad())) {

                    redirectAttributes.addFlashAttribute(
                            "error",
                            "El platillo \"" + item.getNombre()
                                    + "\" ya no está disponible."
                    );

                    return "redirect:/carrito";
                }
            }
        }

        if (!carrito.isEmpty()) {
            String username = authentication.getName();
            mx.edu.iunis.eats.domain.User usuario = userRepository.findByUserName(username).orElse(null);
            if (usuario == null) return "redirect:/login?error=usuarioNoEncontrado";

            BigDecimal total = carrito.stream().map(CarritoItem::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);

            Pedido pedido = new Pedido();
            pedido.setIdUsuario(usuario.getId());
            pedido.setFechaHora(LocalDateTime.now());
            pedido.setTotal(total);
            pedido.setEstado("PENDIENTE");

            pedido = pedidoRepository.save(pedido);

            for (CarritoItem item : carrito) {
                DetallePedido detalle = new DetallePedido();

                detalle.setIdPedido(pedido.getId());

                if (item.getIdCombo() != null) {
                    detalle.setIdCombo(item.getIdCombo());
                    detalle.setIdPlatillo(null);
                } else {
                    detalle.setIdPlatillo(item.getIdPlatillo());
                    detalle.setIdCombo(null);
                }

                detalle.setCantidad(item.getCantidad());
                detalle.setPrecioAplicado(item.getPrecio());

                detallePedidoRepository.save(detalle);
            }
            carrito.clear();
        }
        return "redirect:/mis-pedidos";
    }
}