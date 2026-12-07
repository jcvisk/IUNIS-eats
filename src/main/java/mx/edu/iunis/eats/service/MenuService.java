
package mx.edu.iunis.eats.service;

import mx.edu.iunis.eats.domain.*;
import mx.edu.iunis.eats.dto.ComboMenuDTO;
import mx.edu.iunis.eats.dto.PlatilloMenuDTO;
import mx.edu.iunis.eats.repository.MenuComboRepository;
import mx.edu.iunis.eats.repository.MenuPlatilloRepository;
import mx.edu.iunis.eats.repository.MenuRepository;
import mx.edu.iunis.eats.repository.PeriodoServicioRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
public class MenuService {

    private final MenuRepository menuRepository;
    private final MenuPlatilloRepository menuPlatilloRepository;
    private final MenuComboRepository menuComboRepository;
    private final PeriodoServicioRepository periodoServicioRepository;

    private final PlatilloService platilloService;
    private final ComboService comboService;

    public MenuService(
            MenuRepository menuRepository,
            MenuPlatilloRepository menuPlatilloRepository,
            MenuComboRepository menuComboRepository,
            PeriodoServicioRepository periodoServicioRepository,
            PlatilloService platilloService,
            ComboService comboService) {

        this.menuRepository = menuRepository;
        this.menuPlatilloRepository = menuPlatilloRepository;
        this.menuComboRepository = menuComboRepository;
        this.periodoServicioRepository = periodoServicioRepository;
        this.platilloService = platilloService;
        this.comboService = comboService;
    }

    // Validar y normalizar el tipo de servicio.
    private String validarTipoServicio(String tipoServicio) {

        if (tipoServicio == null) {
            throw new IllegalArgumentException(
                    "Debes seleccionar un tipo de servicio."
            );
        }

        String tipo = tipoServicio.trim().toUpperCase();

        if (!"DESAYUNO".equals(tipo) && !"ALMUERZO".equals(tipo)) {
            throw new IllegalArgumentException(
                    "El tipo de servicio debe ser DESAYUNO o ALMUERZO."
            );
        }

        return tipo;
    }

    // Obtener o crear un periodo para una fecha y tipo de servicio.
    @Transactional
    public PeriodoServicio obtenerOCrearPeriodo(
            LocalDate fecha,
            String tipoServicio,
            LocalTime limiteHora) {

        if (fecha == null || limiteHora == null) {
            throw new IllegalArgumentException(
                    "La fecha y la hora límite son obligatorias."
            );
        }

        String tipo = validarTipoServicio(tipoServicio);

        if (fecha.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "La fecha del servicio no puede estar en el pasado."
            );
        }

        if (fecha.equals(LocalDate.now())
                && !limiteHora.isAfter(LocalTime.now())) {
            throw new IllegalArgumentException(
                    "La hora límite debe ser posterior a la hora actual."
            );
        }

        PeriodoServicio periodo = periodoServicioRepository
                .findByFechaAndTipoServicio(fecha, tipo)
                .orElse(null);

        if (periodo != null) {

            if (!"ABIERTO".equals(periodo.getEstadoPeriodo())) {
                throw new IllegalArgumentException(
                        "No puedes modificar un periodo que ya está cerrado."
                );
            }

            periodo.setLimiteHora(limiteHora);

            return periodoServicioRepository.save(periodo);
        }

        periodo = new PeriodoServicio();
        periodo.setFecha(fecha);
        periodo.setTipoServicio(tipo);
        periodo.setLimiteHora(limiteHora);
        periodo.setEstadoPeriodo("ABIERTO");

        return periodoServicioRepository.save(periodo);
    }

    // Obtener o crear el menú asociado a un periodo.
    @Transactional
    public Menu obtenerOCrearMenu(PeriodoServicio periodo) {

        if (periodo == null || periodo.getId() == null) {
            throw new IllegalArgumentException(
                    "El periodo de servicio no es válido."
            );
        }

        return menuRepository.findByIdPeriodo(periodo.getId())
                .orElseGet(() -> {

                    Menu menu = new Menu();

                    menu.setIdPeriodo(periodo.getId());
                    menu.setFechaPublicacion(LocalDateTime.now());
                    menu.setEstadoPublicacion("BORRADOR");

                    return menuRepository.save(menu);
                });
    }

    // Obtener el menú correspondiente a una fecha y servicio.
    @Transactional(readOnly = true)
    public Menu obtenerMenuPorFecha(
            LocalDate fecha,
            String tipoServicio) {

        if (fecha == null) {
            throw new IllegalArgumentException(
                    "La fecha del servicio es obligatoria."
            );
        }

        String tipo = validarTipoServicio(tipoServicio);

        PeriodoServicio periodo = periodoServicioRepository
                .findByFechaAndTipoServicio(fecha, tipo)
                .orElse(null);

        if (periodo == null) {
            return null;
        }

        return menuRepository.findByIdPeriodo(periodo.getId())
                .orElse(null);
    }

    // Actualizar el contenido de un menú en estado BORRADOR.
    @Transactional
    public void actualizarContenidoMenu(
            Menu menu,
            List<Long> idsPlatillos,
            List<Long> idsCombos) {

        if (menu == null || menu.getId() == null) {
            throw new IllegalArgumentException("El menú no es válido.");
        }

        Menu menuActual = menuRepository.findById(menu.getId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe el menú indicado."
                ));

        if (!"BORRADOR".equals(menuActual.getEstadoPublicacion())) {
            throw new IllegalArgumentException(
                    "Solo puedes modificar un menú que esté en borrador."
            );
        }

        List<Long> platillos = idsPlatillos == null
                ? List.of() : idsPlatillos;

        List<Long> combos = idsCombos == null
                ? List.of() : idsCombos;

        if (platillos.isEmpty() && combos.isEmpty()) {
            throw new IllegalArgumentException(
                    "Debes seleccionar al menos un platillo o combo."
            );
        }

        if (platillos.stream().distinct().count() != platillos.size()) {
            throw new IllegalArgumentException(
                    "No puedes seleccionar el mismo platillo más de una vez."
            );
        }

        if (combos.stream().distinct().count() != combos.size()) {
            throw new IllegalArgumentException(
                    "No puedes seleccionar el mismo combo más de una vez."
            );
        }

        // Validar los platillos antes de modificar el menú.
        for (Long idPlatillo : platillos) {

            if (idPlatillo == null) {
                throw new IllegalArgumentException(
                        "El identificador del platillo no es válido."
                );
            }

            Platillo platillo = platilloService.obtenerPorId(idPlatillo)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "No existe el platillo con ID: " + idPlatillo
                    ));

            if (!Boolean.TRUE.equals(platillo.getDisponibilidad())) {
                throw new IllegalArgumentException(
                        "El platillo " + platillo.getNombre()
                                + " no está disponible en el catálogo."
                );
            }

            if (platillo.getPrecio() == null
                    || platillo.getPrecio().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException(
                        "El precio del platillo debe ser mayor que cero."
                );
            }
        }

        // Validar los combos y sus componentes.
        for (Long idCombo : combos) {

            if (idCombo == null) {
                throw new IllegalArgumentException(
                        "El identificador del combo no es válido."
                );
            }

            Combo combo = comboService.obtenerPorId(idCombo)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "No existe el combo con ID: " + idCombo
                    ));

            if (!Boolean.TRUE.equals(combo.getDisponibilidad())) {
                throw new IllegalArgumentException(
                        "El combo con ID " + idCombo + " no está disponible."
                );
            }

            if (combo.getPrecio() == null
                    || combo.getPrecio().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException(
                        "El precio del combo debe ser mayor que cero."
                );
            }

            List<ComboPlatillo> componentes =
                    comboService.obtenerComponentes(idCombo);

            if (componentes == null || componentes.isEmpty()) {
                throw new IllegalArgumentException(
                        "El combo con ID " + idCombo
                                + " no tiene platillos."
                );
            }

            for (ComboPlatillo componente : componentes) {

                Platillo platillo = platilloService.obtenerPorId(
                        componente.getIdPlatillo()
                ).orElseThrow(() -> new IllegalArgumentException(
                        "Uno de los platillos del combo no existe."
                ));

                if (!Boolean.TRUE.equals(platillo.getDisponibilidad())) {
                    throw new IllegalArgumentException(
                            "El platillo " + platillo.getNombre()
                                    + " que forma parte del combo no está disponible."
                    );
                }
            }
        }

        // Solo después de validar todo se elimina el contenido anterior.
        menuPlatilloRepository.deleteByIdMenu(menuActual.getId());
        menuComboRepository.deleteByIdMenu(menuActual.getId());

        // Guardar los platillos seleccionados con su precio del catálogo.
        for (Long idPlatillo : platillos) {

            Platillo platillo = platilloService.obtenerPorId(idPlatillo)
                    .orElseThrow();

            MenuPlatillo menuPlatillo = new MenuPlatillo();
            menuPlatillo.setIdMenu(menuActual.getId());
            menuPlatillo.setIdPlatillo(platillo.getId());
            menuPlatillo.setPrecioPublicado(platillo.getPrecio());
            menuPlatillo.setDisponibilidad(true);

            menuPlatilloRepository.save(menuPlatillo);
        }

        // Guardar los combos seleccionados con su precio del catálogo.
        for (Long idCombo : combos) {

            Combo combo = comboService.obtenerPorId(idCombo)
                    .orElseThrow();

            MenuCombo menuCombo = new MenuCombo();
            menuCombo.setIdMenu(menuActual.getId());
            menuCombo.setIdCombo(combo.getId());
            menuCombo.setPrecioPublicado(combo.getPrecio());
            menuCombo.setDisponibilidad(true);

            menuComboRepository.save(menuCombo);
        }
    }

    // Guardar un menú completo para un servicio específico.
    @Transactional
    public Menu guardarMenuCompleto(
            LocalDate fecha,
            String tipoServicio,
            LocalTime limiteHora,
            List<Long> idsPlatillos,
            List<Long> idsCombos) {

        PeriodoServicio periodo = obtenerOCrearPeriodo(
                fecha,
                tipoServicio,
                limiteHora
        );

        Menu menu = obtenerOCrearMenu(periodo);

        actualizarContenidoMenu(
                menu,
                idsPlatillos,
                idsCombos
        );

        return menu;
    }

    // Cambiar el estado de publicación de un menú.
    @Transactional
    public Menu cambiarEstadoPublicacion(
            Long idMenu,
            String nuevoEstado) {

        if (idMenu == null) {
            throw new IllegalArgumentException(
                    "El identificador del menú es obligatorio."
            );
        }

        if (!"BORRADOR".equals(nuevoEstado)
                && !"PUBLICADO".equals(nuevoEstado)) {
            throw new IllegalArgumentException(
                    "El estado de publicación no es válido."
            );
        }

        Menu menu = menuRepository.findById(idMenu)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe el menú con ID: " + idMenu
                ));

        if ("PUBLICADO".equals(nuevoEstado)) {

            boolean tienePlatillos =
                    !menuPlatilloRepository.findByIdMenu(idMenu).isEmpty();

            boolean tieneCombos =
                    !menuComboRepository.findByIdMenu(idMenu).isEmpty();

            if (!tienePlatillos && !tieneCombos) {
                throw new IllegalArgumentException(
                        "No puedes publicar un menú vacío."
                );
            }

            PeriodoServicio periodo = periodoServicioRepository
                    .findById(menu.getIdPeriodo())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "No existe el periodo de servicio asociado al menú."
                    ));

            if (!"ABIERTO".equals(periodo.getEstadoPeriodo())) {
                throw new IllegalArgumentException(
                        "No puedes publicar un menú con el periodo cerrado."
                );
            }

            if (periodo.getFecha().isBefore(LocalDate.now())
                    || (periodo.getFecha().equals(LocalDate.now())
                    && !LocalTime.now().isBefore(periodo.getLimiteHora()))) {
                throw new IllegalArgumentException(
                        "No puedes publicar un menú cuyo periodo ya venció."
                );
            }

            menu.setFechaPublicacion(LocalDateTime.now());
        }

        menu.setEstadoPublicacion(nuevoEstado);

        return menuRepository.save(menu);
    }

    // Abrir o cerrar un periodo.
    @Transactional
    public PeriodoServicio cambiarEstadoPeriodo(
            Long idPeriodo,
            String nuevoEstado) {

        if (idPeriodo == null) {
            throw new IllegalArgumentException(
                    "El identificador del periodo es obligatorio."
            );
        }

        if (!"ABIERTO".equals(nuevoEstado)
                && !"CERRADO".equals(nuevoEstado)) {
            throw new IllegalArgumentException(
                    "El estado del periodo no es válido."
            );
        }

        PeriodoServicio periodo = periodoServicioRepository.findById(idPeriodo)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe el periodo con ID: " + idPeriodo
                ));

        if ("ABIERTO".equals(nuevoEstado)
                && (periodo.getFecha().isBefore(LocalDate.now())
                || (periodo.getFecha().equals(LocalDate.now())
                && !LocalTime.now().isBefore(periodo.getLimiteHora())))) {
            throw new IllegalArgumentException(
                    "No puedes abrir un periodo cuya fecha u hora límite ya venció."
            );
        }

        periodo.setEstadoPeriodo(nuevoEstado);

        return periodoServicioRepository.save(periodo);
    }

    // Buscar el menú publicado de una fecha y servicio.
    private Menu buscarMenuPublicado(
            LocalDate fecha,
            String tipoServicio) {

        if (fecha == null) {
            return null;
        }

        String tipo = validarTipoServicio(tipoServicio);

        PeriodoServicio periodo = periodoServicioRepository
                .findByFechaAndTipoServicio(fecha, tipo)
                .orElse(null);

        if (periodo == null) {
            return null;
        }

        return menuRepository
                .findByIdPeriodoAndEstadoPublicacion(
                        periodo.getId(),
                        "PUBLICADO"
                )
                .orElse(null);
    }

    // Obtener los platillos publicados de un servicio.
    @Transactional(readOnly = true)
    public List<PlatilloMenuDTO> obtenerPlatillosPublicados(
            LocalDate fecha,
            String tipoServicio) {

        Menu menu = buscarMenuPublicado(fecha, tipoServicio);

        if (menu == null) {
            return List.of();
        }

        List<MenuPlatillo> elementos =
                menuPlatilloRepository.findByIdMenu(menu.getId());

        return elementos.stream()
                .map(elemento -> {

                    Platillo platillo = platilloService
                            .obtenerPorId(elemento.getIdPlatillo())
                            .orElseThrow();

                    // Validar disponibilidad en menú y catálogo.
                    boolean disponible =
                            Boolean.TRUE.equals(elemento.getDisponibilidad())
                                    && Boolean.TRUE.equals(platillo.getDisponibilidad());

                    return new PlatilloMenuDTO(
                            platillo.getId(),
                            platillo.getNombre(),
                            platillo.getDescripcion(),
                            platillo.getImagen(),
                            platillo.getCategoria(),
                            platillo.getPrecio(),
                            disponible
                    );
                })
                .toList();
    }

    // Obtener los combos publicados de un servicio.
    @Transactional(readOnly = true)
    public List<ComboMenuDTO> obtenerCombosPublicados(
            LocalDate fecha,
            String tipoServicio) {

        Menu menu = buscarMenuPublicado(fecha, tipoServicio);

        if (menu == null) {
            return List.of();
        }

        List<MenuCombo> elementos =
                menuComboRepository.findByIdMenu(menu.getId());

        return elementos.stream()
                .map(elemento -> {

                    Combo combo = comboService
                            .obtenerPorId(elemento.getIdCombo())
                            .orElseThrow();

                    // Validar disponibilidad del combo.
                    boolean comboDisponible =
                            Boolean.TRUE.equals(elemento.getDisponibilidad())
                                    && Boolean.TRUE.equals(combo.getDisponibilidad());

                    // Validar disponibilidad de todos sus componentes.
                    List<ComboPlatillo> componentes =
                            comboService.obtenerComponentes(combo.getId());

                    boolean componentesDisponibles =
                            componentes != null
                                    && !componentes.isEmpty()
                                    && componentes.stream().allMatch(componente ->
                                    platilloService.obtenerPorId(
                                                    componente.getIdPlatillo()
                                            )
                                            .map(platillo ->
                                                    Boolean.TRUE.equals(
                                                            platillo.getDisponibilidad()
                                                    )
                                            )
                                            .orElse(false)
                            );

                    boolean disponible =
                            comboDisponible && componentesDisponibles;

                    return new ComboMenuDTO(
                            combo.getId(),
                            combo.getNombre(),
                            combo.getDescripcion(),
                            combo.getImagen(),
                            combo.getPrecio(),
                            disponible
                    );
                })
                .toList();
    }

    // Comprobar que un platillo pertenece al menú publicado del servicio.
    @Transactional(readOnly = true)
    public MenuPlatillo obtenerPlatilloDelMenu(
            LocalDate fecha,
            String tipoServicio,
            Long idPlatillo) {

        if (idPlatillo == null) {
            return null;
        }

        Menu menu = buscarMenuPublicado(fecha, tipoServicio);

        if (menu == null) {
            return null;
        }

        return menuPlatilloRepository.findByIdMenu(menu.getId())
                .stream()
                .filter(item -> item.getIdPlatillo().equals(idPlatillo))
                .findFirst()
                .orElse(null);
    }

    // Comprobar que un combo pertenece al menú publicado del servicio.
    @Transactional(readOnly = true)
    public MenuCombo obtenerComboDelMenu(
            LocalDate fecha,
            String tipoServicio,
            Long idCombo) {

        if (idCombo == null) {
            return null;
        }

        Menu menu = buscarMenuPublicado(fecha, tipoServicio);

        if (menu == null) {
            return null;
        }

        return menuComboRepository.findByIdMenu(menu.getId())
                .stream()
                .filter(item -> item.getIdCombo().equals(idCombo))
                .findFirst()
                .orElse(null);
    }

    // Comprobar si se pueden recibir pedidos de un servicio.
    @Transactional(readOnly = true)
    public boolean pedidosHabilitados(
            LocalDate fecha,
            String tipoServicio) {

        if (fecha == null) {
            return false;
        }

        String tipo = validarTipoServicio(tipoServicio);

        PeriodoServicio periodo = periodoServicioRepository
                .findByFechaAndTipoServicio(fecha, tipo)
                .orElse(null);

        if (periodo == null) {
            return false;
        }

        if (!"ABIERTO".equals(periodo.getEstadoPeriodo())) {
            return false;
        }

        if (fecha.isBefore(LocalDate.now())) {
            return false;
        }

        return fecha.isAfter(LocalDate.now())
                || LocalTime.now().isBefore(periodo.getLimiteHora());
    }
}
