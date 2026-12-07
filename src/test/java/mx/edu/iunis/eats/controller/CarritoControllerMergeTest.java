
package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.domain.*;
import mx.edu.iunis.eats.repository.DetallePedidoRepository;
import mx.edu.iunis.eats.repository.PedidoRepository;
import mx.edu.iunis.eats.repository.PeriodoServicioRepository;
import mx.edu.iunis.eats.repository.UserRepository;
import mx.edu.iunis.eats.service.ComboService;
import mx.edu.iunis.eats.service.MenuService;
import mx.edu.iunis.eats.service.PlatilloService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.ArgumentCaptor;

import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CarritoControllerMergeTest {

    private CarritoController controller;
    private MockHttpSession session;

    private MenuService menus;
    private PlatilloService platillos;
    private ComboService combos;

    private PeriodoServicioRepository periodos;
    private PedidoRepository pedidos;
    private DetallePedidoRepository detalles;
    private UserRepository usuarios;

    @BeforeEach
    void setUp() {
        controller = new CarritoController();
        session = new MockHttpSession();

        menus = mock(MenuService.class);
        platillos = mock(PlatilloService.class);
        combos = mock(ComboService.class);
        periodos = mock(PeriodoServicioRepository.class);
        pedidos = mock(PedidoRepository.class);
        detalles = mock(DetallePedidoRepository.class);
        usuarios = mock(UserRepository.class);

        ReflectionTestUtils.setField(controller, "menuService", menus);
        ReflectionTestUtils.setField(controller, "platilloService", platillos);
        ReflectionTestUtils.setField(controller, "comboService", combos);
        ReflectionTestUtils.setField(controller, "periodoServicioRepository", periodos);
        ReflectionTestUtils.setField(controller, "pedidoRepository", pedidos);
        ReflectionTestUtils.setField(controller, "detallePedidoRepository", detalles);
        ReflectionTestUtils.setField(controller, "userRepository", usuarios);
    }

    private void publicar(String servicio, long idPeriodo) {
        LocalDate hoy = LocalDate.now();

        PeriodoServicio periodo = new PeriodoServicio();
        periodo.setId(idPeriodo);
        periodo.setFecha(hoy);
        periodo.setTipoServicio(servicio);

        when(menus.pedidosHabilitados(hoy, servicio)).thenReturn(true);

        when(periodos.findByFechaAndTipoServicio(hoy, servicio))
                .thenReturn(Optional.of(periodo));

        when(periodos.findById(idPeriodo)).thenReturn(Optional.of(periodo));

        Platillo platillo = new Platillo();
        platillo.setId(1L);
        platillo.setNombre("Platillo");
        platillo.setPrecio(new BigDecimal("99.00"));
        platillo.setDisponibilidad(true);

        when(platillos.obtenerPorId(1L)).thenReturn(Optional.of(platillo));

        MenuPlatillo publicado = new MenuPlatillo();
        publicado.setDisponibilidad(true);
        publicado.setPrecioPublicado(new BigDecimal("35.00"));

        when(menus.obtenerPlatilloDelMenu(hoy, servicio, 1L))
                .thenReturn(publicado);

        Combo combo = new Combo();
        combo.setId(2L);
        combo.setNombre("Combo");
        combo.setPrecio(new BigDecimal("199.00"));
        combo.setDisponibilidad(true);

        when(combos.obtenerPorId(2L)).thenReturn(Optional.of(combo));

        when(combos.obtenerComponentes(2L))
                .thenReturn(List.of(new ComboPlatillo(2L, 1L, 1)));

        MenuCombo publicadoCombo = new MenuCombo();
        publicadoCombo.setDisponibilidad(true);
        publicadoCombo.setPrecioPublicado(new BigDecimal("50.00"));

        when(menus.obtenerComboDelMenu(hoy, servicio, 2L))
                .thenReturn(publicadoCombo);
    }

    private Map<String, Object> agregar(boolean combo) {
        return combo
                ? controller.agregarCombo(2L, "DESAYUNO", session)
                : controller.agregarAjax(1L, "DESAYUNO", session);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void usaPrecioActualDelCatalogoYConservaRespuestaAjax(boolean combo) {
        publicar("DESAYUNO", 10L);

        Map<String, Object> respuesta = agregar(combo);

        assertEquals(true, respuesta.get("success"));
        assertEquals(1, respuesta.get("count"));
        assertEquals(1, respuesta.get("cantidad"));
        assertEquals(combo ? 199.0 : 99.0, respuesta.get("total"));
        assertEquals(respuesta.get("total"), respuesta.get("subtotal"));
        assertEquals(false, respuesta.get("eliminado"));

        assertEquals(10L, session.getAttribute("idPeriodoCarrito"));
        assertEquals("DESAYUNO", session.getAttribute("tipoServicioCarrito"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void limitaAgregarYAumentarAVeinteUnidades(boolean combo) {
        publicar("DESAYUNO", 10L);

        for (int i = 0; i < 20; i++) {
            assertEquals(true, agregar(combo).get("success"));
        }

        assertEquals(false, agregar(combo).get("success"));

        Map<String, Object> respuesta = combo
                ? controller.aumentarCombo(2L, session)
                : controller.aumentar(1L, session);

        assertEquals(false, respuesta.get("success"));
        assertEquals(20, respuesta.get("cantidad"));
        assertEquals(20, respuesta.get("count"));
    }

    @Test
    void rechazaMezclarServicios() {
        publicar("DESAYUNO", 10L);
        agregar(false);

        publicar("ALMUERZO", 11L);

        Map<String, Object> respuesta =
                controller.agregarCombo(2L, "ALMUERZO", session);

        assertEquals(false, respuesta.get("success"));
        assertEquals(1, respuesta.get("count"));
        assertEquals(10L, session.getAttribute("idPeriodoCarrito"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void restarUltimoProductoLiberaPeriodoYPermiteCambiarServicio(boolean combo) {
        publicar("DESAYUNO", 10L);
        agregar(combo);

        Map<String, Object> respuesta = combo
                ? controller.restarCombo(2L, session)
                : controller.restar(1L, session);

        assertEquals(true, respuesta.get("success"));
        assertEquals(true, respuesta.get("eliminado"));
        assertEquals(0, respuesta.get("count"));

        assertNull(session.getAttribute("idPeriodoCarrito"));
        assertNull(session.getAttribute("tipoServicioCarrito"));
        assertNull(session.getAttribute("fechaServicioCarrito"));

        publicar("ALMUERZO", 11L);

        assertEquals(
                true,
                controller.agregarAjax(1L, "ALMUERZO", session).get("success")
        );
    }

    @Test
    void vaciarConservaMensajeYLiberaPeriodo() {
        publicar("DESAYUNO", 10L);
        agregar(false);

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        assertEquals("redirect:/carrito", controller.vaciar(session, flash));
        assertTrue(flash.getFlashAttributes().containsKey("mensaje"));

        assertNull(session.getAttribute("idPeriodoCarrito"));
        assertNull(session.getAttribute("tipoServicioCarrito"));
        assertNull(session.getAttribute("fechaServicioCarrito"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aumentarRespetaCierreDelServicio(boolean combo) {
        publicar("DESAYUNO", 10L);
        agregar(combo);

        when(menus.pedidosHabilitados(LocalDate.now(), "DESAYUNO"))
                .thenReturn(false);

        Map<String, Object> respuesta = combo
                ? controller.aumentarCombo(2L, session)
                : controller.aumentar(1L, session);

        assertEquals(false, respuesta.get("success"));
        assertEquals(1, respuesta.get("cantidad"));

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void aumentoPrecioPlatilloActualizaCarritoYSolicitaConfirmacion() {
        publicar("DESAYUNO", 10L);
        agregar(false);

        Platillo platilloActualizado = new Platillo();
        platilloActualizado.setId(1L);
        platilloActualizado.setNombre("Platillo");
        platilloActualizado.setPrecio(new BigDecimal("120.00"));
        platilloActualizado.setDisponibilidad(true);

        when(platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(platilloActualizado));

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        assertEquals("redirect:/carrito", resultado);

        @SuppressWarnings("unchecked")
        List<CarritoItem> carritoActualizado =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertEquals(
                new BigDecimal("120.00"),
                carritoActualizado.get(0).getPrecio()
        );

        assertEquals(1, carritoActualizado.get(0).getCantidad());

        assertEquals(
                true,
                session.getAttribute("confirmacionPreciosPendiente")
        );

        assertEquals(
                true,
                flash.getFlashAttributes().get("preciosCambiados")
        );

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void disminucionPrecioPlatilloActualizaCarritoYSolicitaConfirmacion() {
        publicar("DESAYUNO", 10L);
        agregar(false);

        Platillo platilloActualizado = new Platillo();
        platilloActualizado.setId(1L);
        platilloActualizado.setNombre("Platillo");
        platilloActualizado.setPrecio(new BigDecimal("80.00"));
        platilloActualizado.setDisponibilidad(true);

        when(platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(platilloActualizado));

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        assertEquals("redirect:/carrito", resultado);

        @SuppressWarnings("unchecked")
        List<CarritoItem> carritoActualizado =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertEquals(
                new BigDecimal("80.00"),
                carritoActualizado.get(0).getPrecio()
        );

        assertEquals(1, carritoActualizado.get(0).getCantidad());

        assertEquals(
                true,
                session.getAttribute("confirmacionPreciosPendiente")
        );

        assertEquals(
                true,
                flash.getFlashAttributes().get("preciosCambiados")
        );

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void aumentoPrecioComboActualizaCarritoYSolicitaConfirmacion() {
        publicar("DESAYUNO", 10L);
        agregar(true);

        Combo comboActualizado = new Combo();
        comboActualizado.setId(2L);
        comboActualizado.setNombre("Combo");
        comboActualizado.setPrecio(new BigDecimal("220.00"));
        comboActualizado.setDisponibilidad(true);

        when(combos.obtenerPorId(2L))
                .thenReturn(Optional.of(comboActualizado));

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        assertEquals("redirect:/carrito", resultado);

        @SuppressWarnings("unchecked")
        List<CarritoItem> carritoActualizado =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertEquals(
                new BigDecimal("220.00"),
                carritoActualizado.get(0).getPrecio()
        );

        assertEquals(1, carritoActualizado.get(0).getCantidad());

        assertEquals(
                true,
                session.getAttribute("confirmacionPreciosPendiente")
        );

        assertEquals(
                true,
                flash.getFlashAttributes().get("preciosCambiados")
        );

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void cambiosMixtosActualizanTodosLosPreciosEnUnSoloIntento() {
        publicar("DESAYUNO", 10L);

        agregar(false);
        agregar(true);

        Platillo platilloActualizado = new Platillo();
        platilloActualizado.setId(1L);
        platilloActualizado.setNombre("Platillo");
        platilloActualizado.setPrecio(new BigDecimal("120.00"));
        platilloActualizado.setDisponibilidad(true);

        when(platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(platilloActualizado));

        Combo comboActualizado = new Combo();
        comboActualizado.setId(2L);
        comboActualizado.setNombre("Combo");
        comboActualizado.setPrecio(new BigDecimal("180.00"));
        comboActualizado.setDisponibilidad(true);

        when(combos.obtenerPorId(2L))
                .thenReturn(Optional.of(comboActualizado));

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        assertEquals("redirect:/carrito", resultado);

        @SuppressWarnings("unchecked")
        List<CarritoItem> carritoActualizado =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertEquals(2, carritoActualizado.size());

        assertEquals(
                new BigDecimal("120.00"),
                carritoActualizado.stream()
                        .filter(item -> item.getIdPlatillo() != null)
                        .findFirst()
                        .orElseThrow()
                        .getPrecio()
        );

        assertEquals(
                new BigDecimal("180.00"),
                carritoActualizado.stream()
                        .filter(item -> item.getIdCombo() != null)
                        .findFirst()
                        .orElseThrow()
                        .getPrecio()
        );

        assertEquals(
                List.of(1, 1),
                carritoActualizado.stream()
                        .map(CarritoItem::getCantidad)
                        .toList()
        );

        assertEquals(
                true,
                session.getAttribute("confirmacionPreciosPendiente")
        );

        assertEquals(
                true,
                flash.getFlashAttributes().get("preciosCambiados")
        );

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void aumentoYDisminucionConMismoTotalSolicitanNuevaConfirmacion() {
        publicar("DESAYUNO", 10L);

        agregar(false);
        agregar(true);

        Platillo platilloActualizado = new Platillo();
        platilloActualizado.setId(1L);
        platilloActualizado.setNombre("Platillo");
        platilloActualizado.setPrecio(new BigDecimal("120.00"));
        platilloActualizado.setDisponibilidad(true);

        when(platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(platilloActualizado));

        Combo comboActualizado = new Combo();
        comboActualizado.setId(2L);
        comboActualizado.setNombre("Combo");
        comboActualizado.setPrecio(new BigDecimal("178.00"));
        comboActualizado.setDisponibilidad(true);

        when(combos.obtenerPorId(2L))
                .thenReturn(Optional.of(comboActualizado));

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        assertEquals("redirect:/carrito", resultado);

        @SuppressWarnings("unchecked")
        List<CarritoItem> carritoActualizado =
                (List<CarritoItem>) session.getAttribute("carrito");

        BigDecimal totalAnterior = new BigDecimal("298.00");

        BigDecimal totalNuevo = carritoActualizado.stream()
                .map(CarritoItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertEquals(0, totalAnterior.compareTo(totalNuevo));

        assertEquals(
                new BigDecimal("120.00"),
                carritoActualizado.stream()
                        .filter(item -> item.getIdPlatillo() != null)
                        .findFirst()
                        .orElseThrow()
                        .getPrecio()
        );

        assertEquals(
                new BigDecimal("178.00"),
                carritoActualizado.stream()
                        .filter(item -> item.getIdCombo() != null)
                        .findFirst()
                        .orElseThrow()
                        .getPrecio()
        );

        assertEquals(
                true,
                session.getAttribute("confirmacionPreciosPendiente")
        );

        assertEquals(
                true,
                flash.getFlashAttributes().get("preciosCambiados")
        );

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void confirmarGuardaPeriodoYPrecioActualDelCatalogoYLiberaCarrito() {
        publicar("DESAYUNO", 10L);

        agregar(false);
        agregar(true);

        when(usuarios.findByUserName("alumno"))
                .thenReturn(Optional.of(new User(3L, "alumno", "", 1)));

        when(pedidos.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            pedido.setId(100L);
            return pedido;
        });

        assertEquals(
                "redirect:/mis-pedidos",
                controller.confirmar(
                        session,
                        new UsernamePasswordAuthenticationToken("alumno", ""),
                        new RedirectAttributesModelMap()
                )
        );

        ArgumentCaptor<Pedido> pedido =
                ArgumentCaptor.forClass(Pedido.class);

        verify(pedidos).save(pedido.capture());

        assertEquals(10L, pedido.getValue().getIdPeriodo());
        assertEquals(new BigDecimal("298.00"), pedido.getValue().getTotal());

        ArgumentCaptor<DetallePedido> detalle =
                ArgumentCaptor.forClass(DetallePedido.class);

        verify(detalles, times(2)).save(detalle.capture());

        assertEquals(
                List.of(
                        new BigDecimal("99.00"),
                        new BigDecimal("199.00")
                ),
                detalle.getAllValues().stream()
                        .map(DetallePedido::getPrecioAplicado)
                        .toList()
        );

        assertNull(session.getAttribute("idPeriodoCarrito"));

        assertEquals(true, controller.restar(1L, session).get("eliminado"));
    }

    @Test
    void diferenciaDeEscalaDecimalNoSolicitaNuevaConfirmacion() {
        publicar("DESAYUNO", 10L);
        agregar(false);

        Platillo platillo = new Platillo();
        platillo.setId(1L);
        platillo.setNombre("Platillo");
        platillo.setPrecio(new BigDecimal("99.0"));
        platillo.setDisponibilidad(true);

        when(platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(platillo));

        when(usuarios.findByUserName("alumno"))
                .thenReturn(Optional.of(new User(3L, "alumno", "", 1)));

        when(pedidos.save(any(Pedido.class)))
                .thenAnswer(invocation -> {
                    Pedido pedido = invocation.getArgument(0);
                    pedido.setId(100L);
                    return pedido;
                });

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        assertEquals("redirect:/mis-pedidos", resultado);

        verify(pedidos).save(any(Pedido.class));
        verify(detalles).save(any(DetallePedido.class));

        assertFalse(
                flash.getFlashAttributes().containsKey("preciosCambiados")
        );

        assertNull(session.getAttribute("confirmacionPreciosPendiente"));
    }

    @Test
    void segundaConfirmacionConPreciosEstablesGuardaPedidoConImportesActualizados() {
        publicar("DESAYUNO", 10L);

        agregar(false);
        agregar(true);

        Platillo platilloActualizado = new Platillo();
        platilloActualizado.setId(1L);
        platilloActualizado.setNombre("Platillo");
        platilloActualizado.setPrecio(new BigDecimal("120.00"));
        platilloActualizado.setDisponibilidad(true);

        Combo comboActualizado = new Combo();
        comboActualizado.setId(2L);
        comboActualizado.setNombre("Combo");
        comboActualizado.setPrecio(new BigDecimal("220.00"));
        comboActualizado.setDisponibilidad(true);

        when(platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(platilloActualizado));

        when(combos.obtenerPorId(2L))
                .thenReturn(Optional.of(comboActualizado));

        when(usuarios.findByUserName("alumno"))
                .thenReturn(Optional.of(new User(3L, "alumno", "", 1)));

        when(pedidos.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            pedido.setId(100L);
            return pedido;
        });

        var auth = new UsernamePasswordAuthenticationToken("alumno", "");

        RedirectAttributesModelMap primerFlash = new RedirectAttributesModelMap();

        String primeraRespuesta = controller.confirmar(
                session,
                auth,
                primerFlash
        );

        assertEquals("redirect:/carrito", primeraRespuesta);

        assertEquals(
                true,
                session.getAttribute("confirmacionPreciosPendiente")
        );

        verifyNoInteractions(pedidos, detalles);

        RedirectAttributesModelMap segundoFlash = new RedirectAttributesModelMap();

        String segundaRespuesta = controller.confirmar(
                session,
                auth,
                segundoFlash
        );

        assertEquals("redirect:/mis-pedidos", segundaRespuesta);

        ArgumentCaptor<Pedido> pedidoCaptor =
                ArgumentCaptor.forClass(Pedido.class);

        verify(pedidos).save(pedidoCaptor.capture());

        assertEquals(
                new BigDecimal("340.00"),
                pedidoCaptor.getValue().getTotal()
        );

        ArgumentCaptor<DetallePedido> detalleCaptor =
                ArgumentCaptor.forClass(DetallePedido.class);

        verify(detalles, times(2)).save(detalleCaptor.capture());

        List<BigDecimal> preciosGuardados = detalleCaptor.getAllValues()
                .stream()
                .map(DetallePedido::getPrecioAplicado)
                .toList();

        assertEquals(
                List.of(
                        new BigDecimal("120.00"),
                        new BigDecimal("220.00")
                ),
                preciosGuardados
        );

        assertNull(session.getAttribute("idPeriodoCarrito"));
        assertNull(session.getAttribute("confirmacionPreciosPendiente"));
    }

    @Test
    void siElPrecioCambiaNuevamenteSolicitaOtraConfirmacion() {
        publicar("DESAYUNO", 10L);
        agregar(false);

        Platillo primerCambio = new Platillo();
        primerCambio.setId(1L);
        primerCambio.setNombre("Platillo");
        primerCambio.setPrecio(new BigDecimal("120.00"));
        primerCambio.setDisponibilidad(true);

        Platillo segundoCambio = new Platillo();
        segundoCambio.setId(1L);
        segundoCambio.setNombre("Platillo");
        segundoCambio.setPrecio(new BigDecimal("130.00"));
        segundoCambio.setDisponibilidad(true);

        when(platillos.obtenerPorId(1L))
                .thenReturn(
                        Optional.of(primerCambio),
                        Optional.of(segundoCambio)
                );

        var auth = new UsernamePasswordAuthenticationToken("alumno", "");

        RedirectAttributesModelMap primerFlash = new RedirectAttributesModelMap();

        String primeraRespuesta = controller.confirmar(
                session,
                auth,
                primerFlash
        );

        assertEquals("redirect:/carrito", primeraRespuesta);

        @SuppressWarnings("unchecked")
        List<CarritoItem> carritoPrimerCambio =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertEquals(
                new BigDecimal("120.00"),
                carritoPrimerCambio.get(0).getPrecio()
        );

        assertEquals(
                true,
                session.getAttribute("confirmacionPreciosPendiente")
        );

        RedirectAttributesModelMap segundoFlash = new RedirectAttributesModelMap();

        String segundaRespuesta = controller.confirmar(
                session,
                auth,
                segundoFlash
        );

        assertEquals("redirect:/carrito", segundaRespuesta);

        @SuppressWarnings("unchecked")
        List<CarritoItem> carritoSegundoCambio =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertEquals(
                new BigDecimal("130.00"),
                carritoSegundoCambio.get(0).getPrecio()
        );

        assertEquals(
                true,
                session.getAttribute("confirmacionPreciosPendiente")
        );

        assertEquals(
                true,
                segundoFlash.getFlashAttributes().get("preciosCambiados")
        );

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void confirmarRechazaPlatilloQueDejoDeEstarDisponible() {
        publicar("DESAYUNO", 10L);
        agregar(false);

        Platillo noDisponible = new Platillo();
        noDisponible.setId(1L);
        noDisponible.setNombre("Platillo");
        noDisponible.setPrecio(new BigDecimal("99.00"));
        noDisponible.setDisponibilidad(false);

        when(platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(noDisponible));

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        assertEquals("redirect:/carrito", resultado);

        assertEquals(
                true,
                flash.getFlashAttributes().get("productoNoDisponible")
        );

        @SuppressWarnings("unchecked")
        List<CarritoItem> carrito =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertEquals(1, carrito.size());
        assertEquals(1, carrito.get(0).getCantidad());

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void confirmarRechazaComboConPlatilloNoDisponible() {
        publicar("DESAYUNO", 10L);
        agregar(true);

        Platillo noDisponible = new Platillo();
        noDisponible.setId(1L);
        noDisponible.setNombre("Platillo");
        noDisponible.setPrecio(new BigDecimal("99.00"));
        noDisponible.setDisponibilidad(false);

        when(platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(noDisponible));

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        assertEquals("redirect:/carrito", resultado);

        assertEquals(
                true,
                flash.getFlashAttributes().get("productoNoDisponible")
        );

        @SuppressWarnings("unchecked")
        List<CarritoItem> carrito =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertEquals(1, carrito.size());
        assertEquals(1, carrito.get(0).getCantidad());
        assertEquals(2L, carrito.get(0).getIdCombo());

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void confirmarRechazaPlatilloEliminadoDelCatalogo() {
        publicar("DESAYUNO", 10L);
        agregar(false);

        when(platillos.obtenerPorId(1L))
                .thenReturn(Optional.empty());

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        assertEquals("redirect:/carrito", resultado);

        assertEquals(
                true,
                flash.getFlashAttributes().get("productoNoDisponible")
        );

        @SuppressWarnings("unchecked")
        List<CarritoItem> carrito =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertEquals(1, carrito.size());
        assertEquals(1, carrito.get(0).getCantidad());

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void confirmarRechazaComboEliminadoDelCatalogo() {
        publicar("DESAYUNO", 10L);
        agregar(true);

        when(combos.obtenerPorId(2L))
                .thenReturn(Optional.empty());

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        assertEquals("redirect:/carrito", resultado);

        assertEquals(
                true,
                flash.getFlashAttributes().get("productoNoDisponible")
        );

        @SuppressWarnings("unchecked")
        List<CarritoItem> carrito =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertEquals(1, carrito.size());
        assertEquals(1, carrito.get(0).getCantidad());
        assertEquals(2L, carrito.get(0).getIdCombo());

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void confirmarGuardaTotalIgualALaSumaDeLosDetalles() {
        // 1. Preparamos el menú y agregamos un platillo.
        publicar("DESAYUNO", 10L);
        agregar(false);

        // 2. Cambiamos la cantidad del platillo a 2.
        @SuppressWarnings("unchecked")
        List<CarritoItem> carrito =
                (List<CarritoItem>) session.getAttribute("carrito");

        carrito.get(0).setCantidad(2);

        // 3. Configuramos el usuario autenticado.
        when(usuarios.findByUserName("alumno"))
                .thenReturn(Optional.of(new User(3L, "alumno", "", 1)));

        // 4. Simulamos el guardado del pedido.
        when(pedidos.save(any(Pedido.class)))
                .thenAnswer(invocation -> {
                    Pedido pedido = invocation.getArgument(0);
                    pedido.setId(100L);
                    return pedido;
                });

        // 5. Preparamos los capturadores.
        ArgumentCaptor<Pedido> pedidoCaptor =
                ArgumentCaptor.forClass(Pedido.class);

        ArgumentCaptor<DetallePedido> detalleCaptor =
                ArgumentCaptor.forClass(DetallePedido.class);

        RedirectAttributesModelMap flash =
                new RedirectAttributesModelMap();

        // 6. Confirmamos el pedido.
        String resultado = controller.confirmar(
                session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        // 7. Comprobamos que se haya guardado correctamente.
        assertEquals("redirect:/mis-pedidos", resultado);

        verify(pedidos).save(pedidoCaptor.capture());
        verify(detalles).save(detalleCaptor.capture());

        Pedido pedidoGuardado = pedidoCaptor.getValue();
        DetallePedido detalleGuardado = detalleCaptor.getValue();

        // 8. Comprobamos el total del pedido.
        BigDecimal totalEsperado = new BigDecimal("198.00");

        assertEquals(
                0,
                pedidoGuardado.getTotal().compareTo(totalEsperado)
        );

        // 9. Comprobamos el precio y la cantidad del detalle.
        assertEquals(
                0,
                detalleGuardado.getPrecioAplicado()
                        .compareTo(new BigDecimal("99.00"))
        );

        assertEquals(2, detalleGuardado.getCantidad());

        // 10. Calculamos el importe del detalle.
        BigDecimal sumaDetalles = detalleGuardado
                .getPrecioAplicado()
                .multiply(BigDecimal.valueOf(detalleGuardado.getCantidad()));

        // 11. Comprobamos que el total coincida con la suma de los detalles.
        assertEquals(
                0,
                pedidoGuardado.getTotal().compareTo(sumaDetalles)
        );
    }
    @Test
    void siFallaGuardarDetalleSeConservaElCarrito() {
        // 1. Preparamos el menú y agregamos un platillo.
        publicar("DESAYUNO", 10L);
        agregar(false);

        // 2. Configuramos el usuario autenticado.
        when(usuarios.findByUserName("alumno"))
                .thenReturn(Optional.of(new User(3L, "alumno", "", 1)));

        // 3. Simulamos que el pedido se guarda correctamente.
        when(pedidos.save(any(Pedido.class)))
                .thenAnswer(invocation -> {
                    Pedido pedido = invocation.getArgument(0);
                    pedido.setId(100L);
                    return pedido;
                });

        // 4. Simulamos un error al guardar el detalle.
        doThrow(new RuntimeException("Error al guardar el detalle"))
                .when(detalles)
                .save(any(DetallePedido.class));

        // 5. Intentamos confirmar y comprobamos que se produce el error.
        assertThrows(
                RuntimeException.class,
                () -> controller.confirmar(
                        session,
                        new UsernamePasswordAuthenticationToken("alumno", ""),
                        new RedirectAttributesModelMap()
                )
        );

        // 6. Comprobamos que se intentó guardar el pedido y el detalle.
        verify(pedidos).save(any(Pedido.class));
        verify(detalles).save(any(DetallePedido.class));

        // 7. Comprobamos que el carrito continúa en la sesión.
        @SuppressWarnings("unchecked")
        List<CarritoItem> carrito =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertNotNull(carrito);
        assertEquals(1, carrito.size());

        // 8. Comprobamos que se conservan los datos del producto.
        assertEquals(1, carrito.get(0).getCantidad());

        assertEquals(
                0,
                carrito.get(0).getPrecio().compareTo(new BigDecimal("99.00"))
        );

        // 9. Comprobamos que no se liberó el periodo del carrito.
        assertEquals(10L, session.getAttribute("idPeriodoCarrito"));
        assertEquals("DESAYUNO", session.getAttribute("tipoServicioCarrito"));
    }
}
