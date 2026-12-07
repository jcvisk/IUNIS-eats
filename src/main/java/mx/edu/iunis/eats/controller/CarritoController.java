
package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.domain.*;
import mx.edu.iunis.eats.repository.DetallePedidoRepository;
import mx.edu.iunis.eats.repository.PedidoRepository;
import mx.edu.iunis.eats.repository.UserRepository;
import mx.edu.iunis.eats.repository.PeriodoServicioRepository;
import mx.edu.iunis.eats.service.PlatilloService;
import mx.edu.iunis.eats.service.ComboService;
import mx.edu.iunis.eats.service.MenuService;
import mx.edu.iunis.eats.service.HistorialPedidoService;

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
    private static final String ATRIBUTO_CONFIRMACION_PRECIOS =
            "confirmacionPreciosPendiente";

    // ==========================================
    // SERVICIOS Y REPOSITORIOS
    // ==========================================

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

    @Autowired
    private HistorialPedidoService historialPedidoService;

    // ==========================================
    // OBTENER CARRITO
    // ==========================================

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

    // ==========================================
    // VALIDACIONES DEL SERVICIO
    // ==========================================

    private boolean validarTipoServicio(String tipoServicio) {
        return "DESAYUNO".equals(tipoServicio)
                || "ALMUERZO".equals(tipoServicio);
    }

    private void invalidarConfirmacionPrecios(HttpSession session) {
        session.removeAttribute(ATRIBUTO_CONFIRMACION_PRECIOS);
    }

    private void limpiarPeriodoSiCarritoVacio(
            List<CarritoItem> carrito,
            HttpSession session) {

        if (carrito.isEmpty()) {
            session.removeAttribute(ATRIBUTO_PERIODO);
            session.removeAttribute(ATRIBUTO_TIPO);
            session.removeAttribute(ATRIBUTO_FECHA);
            invalidarConfirmacionPrecios(session);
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

    // ==========================================
    // VALIDAR COMPONENTES DE UN COMBO
    // ==========================================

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

    // ==========================================
    // AGREGAR PLATILLO AL CARRITO
    // ==========================================

    private String agregarPlatilloAlCarrito(
            Long id,
            String tipoServicio,
            HttpSession session) {

        if (id == null || id <= 0) {
            return "El identificador del platillo no es válido.";
        }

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

        if (platillo.getPrecio() == null
                || platillo.getPrecio().compareTo(BigDecimal.ZERO) <= 0) {
            return "El precio del platillo no es válido.";
        }

        boolean existe = false;

        for (CarritoItem item : carrito) {

            if (id.equals(item.getIdPlatillo())) {

                if (item.getCantidad() >= 20) {
                    return "No puedes agregar más de 20 unidades.";
                }

                item.setPrecio(platillo.getPrecio());
                item.setCantidad(item.getCantidad() + 1);

                existe = true;
                break;
            }
        }

        if (!existe) {
            carrito.add(new CarritoItem(
                    platillo.getId(),
                    platillo.getNombre(),
                    platillo.getPrecio(),
                    1
            ));
        }

        invalidarConfirmacionPrecios(session);

        return null;
    }

    // ==========================================
    // AGREGAR COMBO AL CARRITO
    // ==========================================

    private String agregarComboAlCarrito(
            Long id,
            String tipoServicio,
            HttpSession session) {

        if (id == null || id <= 0) {
            return "El identificador del combo no es válido.";
        }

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

        if (combo.getPrecio() == null
                || combo.getPrecio().compareTo(BigDecimal.ZERO) <= 0) {
            return "El precio del combo no es válido.";
        }

        boolean existe = false;

        for (CarritoItem item : carrito) {

            if (id.equals(item.getIdCombo())) {

                if (item.getCantidad() >= 20) {
                    return "No puedes agregar más de 20 unidades.";
                }

                item.setPrecio(combo.getPrecio());
                item.setCantidad(item.getCantidad() + 1);

                existe = true;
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
        }

        invalidarConfirmacionPrecios(session);

        return null;
    }

    // ==========================================
    // RESPUESTA DEL CARRITO
    // ==========================================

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

        boolean noDisponible = mensaje != null
                && mensaje.contains("no está disponible");

        Map<String, Object> response = new HashMap<>();
        response.put("success", success);
        response.put("count", count);
        response.put("total", total.doubleValue());
        response.put("cantidad",
                actualizado != null ? actualizado.getCantidad() : 0);
        response.put("subtotal",
                actualizado != null
                        ? actualizado.getSubtotal().doubleValue() : 0);
        response.put("eliminado", actualizado == null);
        response.put("mensaje", mensaje);
        response.put("noDisponible", noDisponible);

        return response;
    }

    // ==========================================
    // VER CARRITO
    // ==========================================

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

        model.addAttribute(
                "confirmacionPreciosPendiente",
                Boolean.TRUE.equals(
                        session.getAttribute(ATRIBUTO_CONFIRMACION_PRECIOS)
                )
        );

        return "estudiante/carrito";
    }

    // ==========================================
    // AGREGAR PLATILLO
    // ==========================================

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

    // ==========================================
    // AGREGAR COMBO
    // ==========================================

    @PostMapping("/agregar-combo/{id}")
    @ResponseBody
    public Map<String, Object> agregarCombo(
            @PathVariable Long id,
            @RequestParam(defaultValue = "ALMUERZO") String tipoServicio,
            HttpSession session) {

        String error = agregarComboAlCarrito(id, tipoServicio, session);

        return crearRespuestaCarrito(
                getCarrito(session),
                "combo",
                id,
                error == null,
                error == null ? "Producto agregado." : error
        );
    }

    // ==========================================
    // AGREGAR PLATILLO POR AJAX
    // ==========================================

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
                "platillo",
                id,
                error == null,
                error == null ? "Producto agregado." : error
        );
    }

    // ==========================================
    // RESTAR PLATILLO
    // ==========================================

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

        Iterator<CarritoItem> iterator = carrito.iterator();

        while (iterator.hasNext()) {

            CarritoItem item = iterator.next();

            if (item.getIdPlatillo() != null
                    && item.getIdPlatillo().equals(id)) {

                item.setCantidad(item.getCantidad() - 1);

                if (item.getCantidad() <= 0) {
                    iterator.remove();
                }

                success = true;
                invalidarConfirmacionPrecios(session);
                break;
            }
        }

        limpiarPeriodoSiCarritoVacio(carrito, session);

        return crearRespuestaCarrito(
                carrito, "platillo", id, success, "");
    }

    // ==========================================
    // RESTAR COMBO
    // ==========================================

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

        Iterator<CarritoItem> iterator = carrito.iterator();

        while (iterator.hasNext()) {

            CarritoItem item = iterator.next();

            if (item.getIdCombo() != null
                    && item.getIdCombo().equals(id)) {

                item.setCantidad(item.getCantidad() - 1);

                if (item.getCantidad() <= 0) {
                    iterator.remove();
                }

                success = true;
                invalidarConfirmacionPrecios(session);
                break;
            }
        }

        limpiarPeriodoSiCarritoVacio(carrito, session);

        return crearRespuestaCarrito(
                carrito, "combo", id, success, "");
    }

    // ==========================================
    // AUMENTAR PLATILLO
    // ==========================================

    @PostMapping("/aumentar/{id}")
    @ResponseBody
    public Map<String, Object> aumentar(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);

        if (id == null || id <= 0) {
            return crearRespuestaCarrito(carrito, "platillo", id, false,
                    "El identificador del platillo no es válido.");
        }

        for (CarritoItem item : carrito) {

            if (id.equals(item.getIdPlatillo())) {

                String tipoServicio =
                        (String) session.getAttribute(ATRIBUTO_TIPO);

                String error =
                        agregarPlatilloAlCarrito(id, tipoServicio, session);

                return crearRespuestaCarrito(
                        carrito,
                        "platillo",
                        id,
                        error == null,
                        error == null ? "" : error
                );
            }
        }

        return crearRespuestaCarrito(carrito, "platillo", id, false,
                "No se encontró el platillo en tu carrito.");
    }

    // ==========================================
    // AUMENTAR COMBO
    // ==========================================

    @PostMapping("/aumentar-combo/{id}")
    @ResponseBody
    public Map<String, Object> aumentarCombo(
            @PathVariable Long id,
            HttpSession session) {

        List<CarritoItem> carrito = getCarrito(session);

        if (id == null || id <= 0) {
            return crearRespuestaCarrito(carrito, "combo", id, false,
                    "El identificador del combo no es válido.");
        }

        for (CarritoItem item : carrito) {

            if (id.equals(item.getIdCombo())) {

                String tipoServicio =
                        (String) session.getAttribute(ATRIBUTO_TIPO);

                String error =
                        agregarComboAlCarrito(id, tipoServicio, session);

                return crearRespuestaCarrito(
                        carrito,
                        "combo",
                        id,
                        error == null,
                        error == null ? "" : error
                );
            }
        }

        return crearRespuestaCarrito(carrito, "combo", id, false,
                "No se encontró el combo en tu carrito.");
    }

    // ==========================================
    // VACIAR CARRITO
    // ==========================================

    @PostMapping("/vaciar")
    public String vaciar(
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        List<CarritoItem> carrito = getCarrito(session);

        if (carrito.isEmpty()) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    "Tu carrito ya está vacío."
            );

        } else {

            carrito.clear();
            invalidarConfirmacionPrecios(session);

            redirectAttributes.addFlashAttribute(
                    "mensaje",
                    "Se vació el carrito correctamente."
            );
        }

        limpiarPeriodoSiCarritoVacio(carrito, session);

        return "redirect:/carrito";
    }

    // ==========================================
    // CONFIRMAR PEDIDO Y REGISTRAR AUDITORÍA
    // ==========================================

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

        // Detectar cambios en los precios del catálogo.
        boolean preciosCambiados = false;

        // Guardar temporalmente los precios actuales.
        // No se modifica todavía el carrito.
        List<BigDecimal> preciosActuales = new ArrayList<>();

        // Validar los productos contra el menú publicado
        // y consultar sus precios actuales en el catálogo.
        for (CarritoItem item : carrito) {

            if (item.getCantidad() == null
                    || item.getCantidad() <= 0
                    || item.getCantidad() > 20) {

                redirectAttributes.addFlashAttribute(
                        "error",
                        "Hay una cantidad de producto no válida.");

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
                            "productoNoDisponible",
                            true
                    );

                    redirectAttributes.addFlashAttribute(
                            "error",
                            "El combo " + item.getNombre()
                                    + " o alguno de sus platillos ya no está disponible.");

                    return "redirect:/carrito";
                }

                BigDecimal precioActual = combo.getPrecio();

                if (precioActual == null
                        || precioActual.compareTo(BigDecimal.ZERO) <= 0) {

                    redirectAttributes.addFlashAttribute(
                            "error",
                            "El precio del combo " + item.getNombre()
                                    + " no es válido.");

                    return "redirect:/carrito";
                }

                // Comparar el precio anterior con el precio actual del catálogo.
                if (item.getPrecio() == null
                        || item.getPrecio().compareTo(precioActual) != 0) {

                    preciosCambiados = true;
                }

                // Guardar el precio sin modificar todavía el carrito.
                preciosActuales.add(precioActual);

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
                            "productoNoDisponible",
                            true
                    );

                    redirectAttributes.addFlashAttribute(
                            "error",
                            "El platillo " + item.getNombre()
                                    + " ya no está disponible.");

                    return "redirect:/carrito";
                }

                BigDecimal precioActual = platillo.getPrecio();

                if (precioActual == null
                        || precioActual.compareTo(BigDecimal.ZERO) <= 0) {

                    redirectAttributes.addFlashAttribute(
                            "error",
                            "El precio del platillo " + item.getNombre()
                                    + " no es válido.");

                    return "redirect:/carrito";
                }

                // Comparar el precio anterior con el precio actual del catálogo.
                if (item.getPrecio() == null
                        || item.getPrecio().compareTo(precioActual) != 0) {

                    preciosCambiados = true;
                }

                // Guardar el precio sin modificar todavía el carrito.
                preciosActuales.add(precioActual);

            } else {

                redirectAttributes.addFlashAttribute(
                        "error",
                        "Hay un producto no válido en tu carrito.");

                return "redirect:/carrito";
            }
        }

        // Todos los productos fueron validados correctamente.
        // Ahora se actualizan sus precios en el carrito.
        for (int i = 0; i < carrito.size(); i++) {
            carrito.get(i).setPrecio(preciosActuales.get(i));
        }

        // Si cambió algún precio, detener el proceso y solicitar
        // que el estudiante revise los nuevos importes.
        if (preciosCambiados) {

            session.setAttribute(
                    ATRIBUTO_CONFIRMACION_PRECIOS,
                    true
            );

            redirectAttributes.addFlashAttribute(
                    "preciosCambiados",
                    true
            );

            redirectAttributes.addFlashAttribute(
                    "mensajePrecio",
                    "El precio de uno o más productos ha cambiado. "
                            + "Revisa los nuevos precios y confirma nuevamente tu pedido."
            );

            return "redirect:/carrito";
        }

        // Los precios ya fueron revisados y no cambiaron.
        // Se elimina la confirmación pendiente antes de continuar.
        session.removeAttribute(ATRIBUTO_CONFIRMACION_PRECIOS);

        // Validar autenticación.
        if (authentication == null) {
            return "redirect:/login";
        }

        // Buscar al usuario.
        String username = authentication.getName();

        User usuario = userRepository
                .findByUserName(username)
                .orElse(null);

        if (usuario == null) {
            redirectAttributes.addFlashAttribute(
                    "error", "No se encontró el usuario.");

            return "redirect:/carrito";
        }

        // Calcular el total con los precios actuales del catálogo.
        // Calcular total.
        BigDecimal total = carrito.stream()
                .map(CarritoItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Crear pedido.
        Pedido pedido = new Pedido();

        pedido.setIdUsuario(usuario.getId());
        pedido.setIdPeriodo(periodo.getId());
        pedido.setFechaHora(LocalDateTime.now());
        pedido.setTotal(total);
        pedido.setEstado("PENDIENTE");

        // Guardar pedido.
        pedido = pedidoRepository.save(pedido);

        // Guardar detalles del pedido.
        // Guardar los detalles con el precio aplicado al momento
        // de confirmar el pedido.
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

        // Registrar creación en el historial de auditoría.
        historialPedidoService.registrarCreacion(pedido);

        // Vaciar carrito y liberar periodo.
        carrito.clear();
        limpiarPeriodoSiCarritoVacio(carrito, session);

        return "redirect:/mis-pedidos";
    }
}
