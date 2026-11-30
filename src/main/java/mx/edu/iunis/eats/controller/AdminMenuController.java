
package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.domain.Menu;
import mx.edu.iunis.eats.domain.MenuPlatillo;
import mx.edu.iunis.eats.domain.MenuCombo;
import mx.edu.iunis.eats.repository.PeriodoServicioRepository;
import mx.edu.iunis.eats.repository.MenuPlatilloRepository;
import mx.edu.iunis.eats.repository.MenuComboRepository;
import mx.edu.iunis.eats.service.ComboService;
import mx.edu.iunis.eats.service.MenuService;
import mx.edu.iunis.eats.service.PlatilloService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class AdminMenuController {

    private final MenuService menuService;
    private final PlatilloService platilloService;
    private final ComboService comboService;
    private final PeriodoServicioRepository periodoServicioRepository;
    private final MenuPlatilloRepository menuPlatilloRepository;
    private final MenuComboRepository menuComboRepository;

    public AdminMenuController(
            MenuService menuService,
            PlatilloService platilloService,
            ComboService comboService,
            PeriodoServicioRepository periodoServicioRepository,
            MenuPlatilloRepository menuPlatilloRepository,
            MenuComboRepository menuComboRepository) {

        this.menuService = menuService;
        this.platilloService = platilloService;
        this.comboService = comboService;
        this.periodoServicioRepository = periodoServicioRepository;
        this.menuPlatilloRepository = menuPlatilloRepository;
        this.menuComboRepository = menuComboRepository;
    }

    @GetMapping("/admin/publicar-menu")
    public String mostrarFormulario(
            @RequestParam(defaultValue = "ALMUERZO") String tipoServicio,
            @RequestParam(required = false) LocalDate fechaServicio,
            Model model) {

        String tipo = validarTipo(tipoServicio);

        LocalDate fecha = fechaServicio != null
                ? fechaServicio
                : LocalDate.now();

        cargarFormulario(model, tipo, fecha);

        return "admin/publicar-menu";
    }

    private void cargarFormulario(
            Model model,
            String tipoServicio,
            LocalDate fecha) {

        Menu menu = menuService.obtenerMenuPorFecha(
                fecha,
                tipoServicio
        );

        var periodo = periodoServicioRepository
                .findByFechaAndTipoServicio(fecha, tipoServicio)
                .orElse(null);

        Map<Long, MenuPlatillo> platillosSeleccionados = new HashMap<>();
        Map<Long, MenuCombo> combosSeleccionados = new HashMap<>();

        if (menu != null) {

            List<MenuPlatillo> relacionesPlatillos =
                    menuPlatilloRepository.findByIdMenu(menu.getId());

            for (MenuPlatillo relacion : relacionesPlatillos) {
                platillosSeleccionados.put(
                        relacion.getIdPlatillo(),
                        relacion
                );
            }

            List<MenuCombo> relacionesCombos =
                    menuComboRepository.findByIdMenu(menu.getId());

            for (MenuCombo relacion : relacionesCombos) {
                combosSeleccionados.put(
                        relacion.getIdCombo(),
                        relacion
                );
            }
        }

        model.addAttribute("tipoServicio", tipoServicio);
        model.addAttribute("fechaServicio", fecha);
        model.addAttribute("idMenu", menu != null ? menu.getId() : null);

        model.addAttribute(
                "estadoPublicacion",
                menu != null ? menu.getEstadoPublicacion() : null
        );

        model.addAttribute(
                "idPeriodo",
                periodo != null ? periodo.getId() : null
        );

        model.addAttribute(
                "horaLimite",
                periodo != null ? periodo.getLimiteHora() : null
        );

        model.addAttribute("platillosSeleccionados", platillosSeleccionados);
        model.addAttribute("combosSeleccionados", combosSeleccionados);

        model.addAttribute("platillos", platilloService.obtenerTodos());
        model.addAttribute("combos", comboService.listarTodos());

        model.addAttribute("pageTitle", "Publicar menú");
        model.addAttribute("breadcrumb", "Menú del día / Publicación");
        model.addAttribute("pantallaActual", "menu");
    }

    private String validarTipo(String tipoServicio) {

        if (tipoServicio == null) {
            return "ALMUERZO";
        }

        String tipo = tipoServicio.trim().toUpperCase();

        if (!"DESAYUNO".equals(tipo) && !"ALMUERZO".equals(tipo)) {
            return "ALMUERZO";
        }

        return tipo;
    }

    @PostMapping("/admin/publicar-menu")
    public String guardarMenu(
            @RequestParam LocalDate fechaServicio,
            @RequestParam String tipoServicio,
            @RequestParam LocalTime horaLimite,
            @RequestParam(required = false) List<Long> idsPlatillos,
            @RequestParam(required = false) List<Long> idsCombos,
            @RequestParam Map<String, String> parametros,
            RedirectAttributes redirectAttributes) {

        String tipo = validarTipo(tipoServicio);

        try {
            Map<Long, BigDecimal> preciosPlatillos = new HashMap<>();
            Map<Long, BigDecimal> preciosCombos = new HashMap<>();

            for (Map.Entry<String, String> parametro : parametros.entrySet()) {

                String nombre = parametro.getKey();
                String valor = parametro.getValue();

                if (nombre.startsWith("precioPlatillo_")
                        && valor != null && !valor.isBlank()) {

                    Long id = Long.parseLong(
                            nombre.substring("precioPlatillo_".length())
                    );

                    preciosPlatillos.put(id, new BigDecimal(valor));
                }

                if (nombre.startsWith("precioCombo_")
                        && valor != null && !valor.isBlank()) {

                    Long id = Long.parseLong(
                            nombre.substring("precioCombo_".length())
                    );

                    preciosCombos.put(id, new BigDecimal(valor));
                }
            }

            menuService.guardarMenuCompleto(
                    fechaServicio,
                    tipo,
                    horaLimite,
                    idsPlatillos,
                    preciosPlatillos,
                    idsCombos,
                    preciosCombos
            );

            redirectAttributes.addFlashAttribute(
                    "mensajeExito",
                    "El menú se guardó correctamente como borrador."
            );

        } catch (NumberFormatException e) {
            redirectAttributes.addFlashAttribute(
                    "mensajeError",
                    "Revisa que los precios y los identificadores sean válidos."
            );

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(
                    "mensajeError",
                    e.getMessage()
            );
        }

        return "redirect:/admin/publicar-menu?tipoServicio="
                + tipo + "&fechaServicio=" + fechaServicio;
    }

    @PostMapping("/admin/publicar-menu/publicar")
    public String publicarMenu(
            @RequestParam Long idMenu,
            @RequestParam String tipoServicio,
            @RequestParam LocalDate fechaServicio,
            RedirectAttributes redirectAttributes) {

        String tipo = validarTipo(tipoServicio);

        try {
            menuService.cambiarEstadoPublicacion(idMenu, "PUBLICADO");

            redirectAttributes.addFlashAttribute(
                    "mensajeExito",
                    "El menú se publicó correctamente."
            );

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(
                    "mensajeError",
                    e.getMessage()
            );
        }

        return "redirect:/admin/publicar-menu?tipoServicio="
                + tipo + "&fechaServicio=" + fechaServicio;
    }

    // Despublicar menú conservando sus platillos, combos y precios.
    @PostMapping("/admin/publicar-menu/despublicar")
    public String despublicarMenu(
            @RequestParam Long idMenu,
            @RequestParam String tipoServicio,
            @RequestParam LocalDate fechaServicio,
            RedirectAttributes redirectAttributes) {

        String tipo = validarTipo(tipoServicio);

        try {
            menuService.cambiarEstadoPublicacion(idMenu, "BORRADOR");

            redirectAttributes.addFlashAttribute(
                    "mensajeExito",
                    "El menú se despublicó correctamente."
            );

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(
                    "mensajeError",
                    e.getMessage()
            );
        }

        return "redirect:/admin/publicar-menu?tipoServicio="
                + tipo + "&fechaServicio=" + fechaServicio;
    }

    @PostMapping("/admin/periodo/cambiar-estado")
    public String cambiarEstadoPeriodo(
            @RequestParam Long idPeriodo,
            @RequestParam String nuevoEstado,
            @RequestParam String tipoServicio,
            @RequestParam LocalDate fechaServicio,
            RedirectAttributes redirectAttributes) {

        String tipo = validarTipo(tipoServicio);

        try {
            menuService.cambiarEstadoPeriodo(idPeriodo, nuevoEstado);

            redirectAttributes.addFlashAttribute(
                    "mensajeExito",
                    "El estado del periodo se actualizó correctamente."
            );

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(
                    "mensajeError",
                    e.getMessage()
            );
        }

        return "redirect:/admin/publicar-menu?tipoServicio="
                + tipo + "&fechaServicio=" + fechaServicio;
    }
}
