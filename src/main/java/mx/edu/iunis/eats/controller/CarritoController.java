
package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.domain.*;
import mx.edu.iunis.eats.repository.DetallePedidoRepository;
import mx.edu.iunis.eats.repository.PedidoRepository;
import mx.edu.iunis.eats.repository.UserRepository;
import mx.edu.iunis.eats.repository.PeriodoServicioRepository;
import mx.edu.iunis.eats.service.PlatilloService;
import mx.edu.iunis.eats.service.ComboService;
import mx.edu.iunis.eats.service.MenuService;

import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/carrito")
public class CarritoController {

    private static final String ATRIBUTO_CARRITO = "carrito";
    private static final String ATRIBUTO_PERIODO = "idPeriodoCarrito";
    private static final String ATRIBUTO_TIPO = "tipoServicioCarrito";
    private static final String ATRIBUTO_FECHA = "fechaServicioCarrito";

    @Autowired
    private PlatilloService platilloService;

    @Autowired
    private ComboService comboService;

    @Autowired
    private MenuService menuService;

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private DetallePedidoRepository detallePedidoRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PeriodoServicioRepository periodoServicioRepository;

    @SuppressWarnings("unchecked")
    private List<CarritoItem> getCarrito(HttpSession session) {
        List<CarritoItem> carrito =
                (List<CarritoItem>) session.getAttribute(ATRIBUTO_CARRITO);

        if (carrito == null) {
            carrito = new ArrayList<>();
            session.setAttribute(ATRIBUTO_CARRITO, carrito);
        }

        return carrito;
    }

    private boolean validarTipoServicio(String tipoServicio) {
        return "DESAYUNO".equals(tipoServicio)
                || "ALMUERZO".equals(tipoServicio);
    }

    private void limpiarPeriodoSiCarritoVacio(
            List<CarritoItem> carrito,
            HttpSession session) {

        if (carrito.isEmpty()) {
            session.removeAttribute(ATRIBUTO_PERIODO);
            session.removeAttribute(ATRIBUTO_TIPO);
            session.removeAttribute(ATRIBUTO_FECHA);
        }
    }

    private String validarYAsignarPeriodo(
            PeriodoServicio periodo,
            String tipoServicio,
            LocalDate fecha,
            List<CarritoItem> carrito,
            HttpSession session) {

        Long idPeriodoActual =
                (Long) session.getAttribute(ATRIBUTO_PERIODO);

        if (!carrito.isEmpty() && idPeriodoActual != null
                && !idPeriodoActual.equals(periodo.getId())) {

            return "Tu carrito ya contiene productos de otro servicio. "
                    + "Vacía el carrito antes de cambiar de desayuno a almuerzo "
                    + "o viceversa.";
        }

        session.setAttribute(ATRIBUTO_PERIODO, periodo.getId());
        session.setAttribute(ATRIBUTO_TIPO, tipoServicio);
        session.setAttribute(ATRIBUTO_FECHA, fecha);

        return null;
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

            if (platillo == null
                    || !Boolean.TRUE.equals(platillo.getDisponibilidad())) {
                return false;
            }
        }

        return true;
    }

    private String agregarPlatilloAlCarrito(
            Long id,
            String tipoServicio,
            HttpSession session) {

        LocalDate fecha = LocalDate.now();

        if (!validarTipoServicio(tipoServicio)) {
            return "El tipo de servicio no es válido.";
        }

        if (!menuService.pedidosHabilitados(fecha, tipoServicio)) {
            return "Los pedidos de este servicio están cerrados.";
        }

        PeriodoServicio periodo = periodoServicioRepository
                .findByFechaAndTipoServicio(fecha, tipoServicio)
                .orElse(null);

        if (periodo == null) {
            return "No existe un periodo para este servicio.";
        }

        Platillo platillo =
                platilloService.obtenerPorId(id).orElse(null);

        if (platillo == null
                || !Boolean.TRUE.equals(platillo.getDisponibilidad())) {
            return "El platillo no está disponible.";
        }

        MenuPlatillo menuPlatillo =
                menuService.obtenerPlatilloDelMenu(fecha, tipoServicio, id);

        if (menuPlatillo == null
                || !Boolean.TRUE.equals(menuPlatillo.getDisponibilidad())) {
            return "El platillo no está disponible en el menú publicado.";
        }

        List<CarritoItem> carrito = getCarrito(session);

        String error = validarYAsignarPeriodo(
                periodo, tipoServicio, fecha, carrito, session);

        if (error != null) {
            return error;
        }

        boolean existe = false;

        for (CarritoItem item : carrito) {

            if (id.equals(item.getIdPlatillo())) {
                item.setPrecio(menuPlatillo.getPrecioPublicado());
                item.setCantidad(item.getCantidad() + 1);
                existe = true;
                break;
            }
        }

        if (!existe) {
            carrito.add(new CarritoItem(
                    platillo.getId(),
                    platillo.getNombre(),
                    menuPlatillo.getPrecioPublicado(),
                    1
            ));
        }

        return null;
    }

    private String agregarComboAlCarrito(
            Long id,
            String tipoServicio,
            HttpSession session) {

        LocalDate fecha = LocalDate.now();

        if (!validarTipoServicio(tipoServicio)) {
            return "El tipo de servicio no es válido.";
        }

        if (!menuService.pedidosHabilitados(fecha, tipoServicio)) {
            return "Los pedidos de este servicio están cerrados.";
        }

        PeriodoServicio periodo = periodoServicioRepository
                .findByFechaAndTipoServicio(fecha, tipoServicio)
                .orElse(null);

        if (periodo == null) {
            return "No existe un periodo para este servicio.";
        }

        Combo combo = comboService.obtenerPorId(id).orElse(null);

        if (combo == null
                || !Boolean.TRUE.equals(combo.getDisponibilidad())
                || !componentesDisponibles(id)) {
            return "El combo o alguno de sus platillos no está disponible.";
        }

        MenuCombo menuCombo =
                menuService.obtenerComboDelMenu(fecha, tipoServicio, id);

        if (menuCombo == null
                || !Boolean.TRUE.equals(menuCombo.getDisponibilidad())) {
            return "El combo no está disponible en el menú publicado.";
        }

        List<CarritoItem> carrito = getCarrito(session);

        String error = validarYAsignarPeriodo(
                periodo, tipoServicio, fecha, carrito, session);

        if (error != null) {
            return error;
        }

        boolean existe = false;

        for (CarritoItem item : carrito) {

            if (id.equals(item.getIdCombo())) {
                item.setPrecio(menuCombo.getPrecioPublicado());
                item.setCantidad(item.getCantidad() + 1);
                existe = true;
                break;
            }
        }

        if (!existe) {
            carrito.add(new CarritoItem(
                    combo.getNombre(),
                    menuCombo.getPrecioPublicado(),
                    1,
                    combo.getId()
            ));
        }

        return null;
    }

    private Map<String, Object> crearRespuestaCarrito(
            List<CarritoItem> carrito,
            boolean exito,
            String mensaje) {

        BigDecimal total = carrito.stream()
                .map(CarritoItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int count = carrito.stream()
                .mapToInt(CarritoItem::getCantidad)
                .sum();

        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("success", exito);
        respuesta.put("count", count);
        respuesta.put("total", total.doubleValue());
        respuesta.put("mensaje", mensaje);

        return respuesta;
    }

    @GetMapping
    public String verCarrito(HttpSession session, Model model) {

        List<CarritoItem> carrito = getCarrito(session);

        BigDecimal total = carrito.stream()
                .map(CarritoItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        model.addAttribute("carrito", carrito);
        model.addAttribute("total", total);
        model.addAttribute("pageTitle", "Tu pedido");
        model.addAttribute("tipoServicioCarrito",
                session.getAttribute(ATRIBUTO_TIPO));
        model.addAttribute("fechaServicioCarrito",
                session.getAttribute(ATRIBUTO_FECHA));

        return "estudiante/carrito";
    }

    @PostMapping("/agregar/{id}")
    public String agregar(
            @PathVariable Long id,
            @RequestParam(defaultValue = "ALMUERZO") String tipoServicio,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String error =
                agregarPlatilloAlCarrito(id, tipoServicio, session);

        if (error != null) {
            redirectAttributes.addFlashAttribute("error", error);
        }

        return "redirect:/menu";
    }

    @PostMapping("/agregar-combo/{id}")
    public String agregarCombo(
            @PathVariable Long id,
            @RequestParam(defaultValue = "ALMUERZO") String tipoServicio,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        String error =
                agregarComboAlCarrito(id, tipoServicio, session);

        if (error != null) {
            redirectAttributes.addFlashAttribute("error", error);
        }

        return "redirect:/menu";
    }

    @PostMapping("/agregar-ajax/{id}")
    @ResponseBody
    public Map<String, Object> agregarAjax(
            @PathVariable Long id,
            @RequestParam(defaultValue = "ALMUERZO") String tipoServicio,
            HttpSession session) {

        String error =
                agregarPlatilloAlCarrito(id, tipoServicio, session);

        List<CarritoItem> carrito = getCarrito(session);

        return crearRespuestaCarrito(
                carrito,
                error == null,
                error == null ? "Producto agregado." : error
        );
    }

    @PostMapping("/restar/{id}")
    public String restar(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);

        Iterator<CarritoItem> iterator = carrito.iterator();

        while (iterator.hasNext()) {

            CarritoItem item = iterator.next();

            if (id.equals(item.getIdPlatillo())) {

                item.setCantidad(item.getCantidad() - 1);

                if (item.getCantidad() <= 0) {
                    iterator.remove();
                }

                break;
            }
        }

        limpiarPeriodoSiCarritoVacio(carrito, session);

        return "redirect:/carrito";
    }

    @PostMapping("/restar-combo/{id}")
    public String restarCombo(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);

        Iterator<CarritoItem> iterator = carrito.iterator();

        while (iterator.hasNext()) {

            CarritoItem item = iterator.next();

            if (id.equals(item.getIdCombo())) {

                item.setCantidad(item.getCantidad() - 1);

                if (item.getCantidad() <= 0) {
                    iterator.remove();
                }

                break;
            }
        }

        limpiarPeriodoSiCarritoVacio(carrito, session);

        return "redirect:/carrito";
    }

    @PostMapping("/aumentar/{id}")
    public String aumentar(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);

        for (CarritoItem item : carrito) {

            if (id.equals(item.getIdPlatillo())) {
                item.setCantidad(item.getCantidad() + 1);
                break;
            }
        }

        return "redirect:/carrito";
    }

    @PostMapping("/aumentar-combo/{id}")
    public String aumentarCombo(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);

        for (CarritoItem item : carrito) {

            if (id.equals(item.getIdCombo())) {
                item.setCantidad(item.getCantidad() + 1);
                break;
            }
        }

        return "redirect:/carrito";
    }

    @PostMapping("/vaciar")
    public String vaciar(HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);
        carrito.clear();

        limpiarPeriodoSiCarritoVacio(carrito, session);

        return "redirect:/carrito";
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
                    "error", "Tu carrito está vacío.");
            return "redirect:/carrito";
        }

        Long idPeriodo =
                (Long) session.getAttribute(ATRIBUTO_PERIODO);

        String tipoServicio =
                (String) session.getAttribute(ATRIBUTO_TIPO);

        LocalDate fecha =
                (LocalDate) session.getAttribute(ATRIBUTO_FECHA);

        if (idPeriodo == null || tipoServicio == null || fecha == null
                || !validarTipoServicio(tipoServicio)) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    "No se pudo identificar el periodo de tu carrito.");
            return "redirect:/carrito";
        }

        PeriodoServicio periodo = periodoServicioRepository
                .findById(idPeriodo)
                .orElse(null);

        if (periodo == null
                || !fecha.equals(periodo.getFecha())
                || !tipoServicio.equals(periodo.getTipoServicio())) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    "El periodo asociado a tu carrito ya no es válido.");
            return "redirect:/carrito";
        }

        PeriodoServicio periodoActual = periodoServicioRepository
                .findByFechaAndTipoServicio(fecha, tipoServicio)
                .orElse(null);

        if (periodoActual == null
                || !idPeriodo.equals(periodoActual.getId())
                || !menuService.pedidosHabilitados(fecha, tipoServicio)) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    "Los pedidos de este servicio están cerrados.");
            return "redirect:/carrito";
        }

        // Validar los productos contra el menú publicado.
        for (CarritoItem item : carrito) {

            if (item.getCantidad() == null || item.getCantidad() <= 0) {
                redirectAttributes.addFlashAttribute(
                        "error", "Hay una cantidad de producto no válida.");
                return "redirect:/carrito";
            }

            if (item.getIdCombo() != null) {

                MenuCombo menuCombo = menuService.obtenerComboDelMenu(
                        fecha, tipoServicio, item.getIdCombo());

                Combo combo = comboService
                        .obtenerPorId(item.getIdCombo())
                        .orElse(null);

                if (menuCombo == null
                        || !Boolean.TRUE.equals(menuCombo.getDisponibilidad())
                        || combo == null
                        || !Boolean.TRUE.equals(combo.getDisponibilidad())
                        || !componentesDisponibles(item.getIdCombo())) {

                    redirectAttributes.addFlashAttribute(
                            "error",
                            "El combo " + item.getNombre()
                                    + " o alguno de sus platillos ya no está disponible.");
                    return "redirect:/carrito";
                }

                item.setPrecio(menuCombo.getPrecioPublicado());

            } else if (item.getIdPlatillo() != null) {

                MenuPlatillo menuPlatillo =
                        menuService.obtenerPlatilloDelMenu(
                                fecha, tipoServicio, item.getIdPlatillo());

                Platillo platillo = platilloService
                        .obtenerPorId(item.getIdPlatillo())
                        .orElse(null);

                if (menuPlatillo == null
                        || !Boolean.TRUE.equals(menuPlatillo.getDisponibilidad())
                        || platillo == null
                        || !Boolean.TRUE.equals(platillo.getDisponibilidad())) {

                    redirectAttributes.addFlashAttribute(
                            "error",
                            "El platillo " + item.getNombre()
                                    + " ya no está disponible.");
                    return "redirect:/carrito";
                }

                item.setPrecio(menuPlatillo.getPrecioPublicado());

            } else {

                redirectAttributes.addFlashAttribute(
                        "error", "Hay un producto no válido en tu carrito.");
                return "redirect:/carrito";
            }
        }

        if (authentication == null) {
            return "redirect:/login";
        }

        String username = authentication.getName();

        User usuario =
                userRepository.findByUserName(username).orElse(null);

        if (usuario == null) {
            redirectAttributes.addFlashAttribute(
                    "error", "No se encontró el usuario.");
            return "redirect:/carrito";
        }

        BigDecimal total = carrito.stream()
                .map(CarritoItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Pedido pedido = new Pedido();

        pedido.setIdUsuario(usuario.getId());
        pedido.setIdPeriodo(periodo.getId());
        pedido.setFechaHora(LocalDateTime.now());
        pedido.setTotal(total);
        pedido.setEstado("PENDIENTE");

        pedido = pedidoRepository.save(pedido);

        // Guardar los detalles del pedido.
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

        // Vaciar el carrito y liberar el periodo asociado.
        carrito.clear();
        limpiarPeriodoSiCarritoVacio(carrito, session);

        return "redirect:/mis-pedidos";
    }
}
