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
import static org.mockito.ArgumentMatchers.any;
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
        when(menus.obtenerPlatilloDelMenu(hoy, servicio, 1L)).thenReturn(publicado);

        Combo combo = new Combo();
        combo.setId(2L);
        combo.setNombre("Combo");
        combo.setPrecio(new BigDecimal("199.00"));
        combo.setDisponibilidad(true);
        when(combos.obtenerPorId(2L)).thenReturn(Optional.of(combo));
        when(combos.obtenerComponentes(2L)).thenReturn(List.of(new ComboPlatillo(2L, 1L, 1)));
        MenuCombo publicadoCombo = new MenuCombo();
        publicadoCombo.setDisponibilidad(true);
        publicadoCombo.setPrecioPublicado(new BigDecimal("50.00"));
        when(menus.obtenerComboDelMenu(hoy, servicio, 2L)).thenReturn(publicadoCombo);
    }

    private Map<String, Object> agregar(boolean combo) {
        return combo ? controller.agregarCombo(2L, "DESAYUNO", session)
                : controller.agregarAjax(1L, "DESAYUNO", session);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void usaPrecioPublicadoYConservaRespuestaAjax(boolean combo) {
        publicar("DESAYUNO", 10L);
        Map<String, Object> respuesta = agregar(combo);
        assertEquals(true, respuesta.get("success"));
        assertEquals(1, respuesta.get("count"));
        assertEquals(1, respuesta.get("cantidad"));
        assertEquals(combo ? 50.0 : 35.0, respuesta.get("total"));
        assertEquals(respuesta.get("total"), respuesta.get("subtotal"));
        assertEquals(false, respuesta.get("eliminado"));
        assertEquals(10L, session.getAttribute("idPeriodoCarrito"));
        assertEquals("DESAYUNO", session.getAttribute("tipoServicioCarrito"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void limitaAgregarYAumentarAVeinteUnidades(boolean combo) {
        publicar("DESAYUNO", 10L);
        for (int i = 0; i < 20; i++) assertEquals(true, agregar(combo).get("success"));
        assertEquals(false, agregar(combo).get("success"));
        Map<String, Object> respuesta = combo ? controller.aumentarCombo(2L, session)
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
        Map<String, Object> respuesta = controller.agregarCombo(2L, "ALMUERZO", session);
        assertEquals(false, respuesta.get("success"));
        assertEquals(1, respuesta.get("count"));
        assertEquals(10L, session.getAttribute("idPeriodoCarrito"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void restarUltimoProductoLiberaPeriodoYPermiteCambiarServicio(boolean combo) {
        publicar("DESAYUNO", 10L);
        agregar(combo);
        Map<String, Object> respuesta = combo ? controller.restarCombo(2L, session)
                : controller.restar(1L, session);
        assertEquals(true, respuesta.get("success"));
        assertEquals(true, respuesta.get("eliminado"));
        assertEquals(0, respuesta.get("count"));
        assertNull(session.getAttribute("idPeriodoCarrito"));
        assertNull(session.getAttribute("tipoServicioCarrito"));
        assertNull(session.getAttribute("fechaServicioCarrito"));
        publicar("ALMUERZO", 11L);
        assertEquals(true, controller.agregarAjax(1L, "ALMUERZO", session).get("success"));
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
        when(menus.pedidosHabilitados(LocalDate.now(), "DESAYUNO")).thenReturn(false);
        Map<String, Object> respuesta = combo ? controller.aumentarCombo(2L, session)
                : controller.aumentar(1L, session);
        assertEquals(false, respuesta.get("success"));
        assertEquals(1, respuesta.get("cantidad"));
        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void confirmarGuardaPeriodoYPrecioPublicadoYLiberaCarrito() {
        publicar("DESAYUNO", 10L);
        agregar(false);
        agregar(true);
        when(usuarios.findByUserName("alumno")).thenReturn(Optional.of(new User(3L, "alumno", "", 1)));
        when(pedidos.save(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            pedido.setId(100L);
            return pedido;
        });
        assertEquals("redirect:/mis-pedidos", controller.confirmar(session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                new RedirectAttributesModelMap()));
        ArgumentCaptor<Pedido> pedido = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidos).save(pedido.capture());
        assertEquals(10L, pedido.getValue().getIdPeriodo());
        assertEquals(new BigDecimal("85.00"), pedido.getValue().getTotal());
        ArgumentCaptor<DetallePedido> detalle = ArgumentCaptor.forClass(DetallePedido.class);
        verify(detalles, times(2)).save(detalle.capture());
        assertEquals(List.of(new BigDecimal("35.00"), new BigDecimal("50.00")),
                detalle.getAllValues().stream().map(DetallePedido::getPrecioAplicado).toList());
        assertNull(session.getAttribute("idPeriodoCarrito"));
        assertEquals(true, controller.restar(1L, session).get("eliminado"));
    }
}
