
package mx.edu.iunis.eats.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import mx.edu.iunis.eats.domain.Combo;
import mx.edu.iunis.eats.domain.ComboPlatillo;
import mx.edu.iunis.eats.domain.DetallePedido;
import mx.edu.iunis.eats.domain.MenuCombo;
import mx.edu.iunis.eats.domain.MenuPlatillo;
import mx.edu.iunis.eats.domain.Pedido;
import mx.edu.iunis.eats.domain.PeriodoServicio;
import mx.edu.iunis.eats.domain.Platillo;
import mx.edu.iunis.eats.domain.User;
import mx.edu.iunis.eats.repository.DetallePedidoRepository;
import mx.edu.iunis.eats.repository.PedidoRepository;
import mx.edu.iunis.eats.repository.PeriodoServicioRepository;
import mx.edu.iunis.eats.repository.UserRepository;
import mx.edu.iunis.eats.service.ComboService;
import mx.edu.iunis.eats.service.MenuService;
import mx.edu.iunis.eats.service.PlatilloService;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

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
        this.controller = new CarritoController();
        this.session = new MockHttpSession();

        this.menus = Mockito.mock(MenuService.class);
        this.platillos = Mockito.mock(PlatilloService.class);
        this.combos = Mockito.mock(ComboService.class);
        this.periodos = Mockito.mock(PeriodoServicioRepository.class);
        this.pedidos = Mockito.mock(PedidoRepository.class);
        this.detalles = Mockito.mock(DetallePedidoRepository.class);
        this.usuarios = Mockito.mock(UserRepository.class);

        ReflectionTestUtils.setField(this.controller, "menuService", this.menus);
        ReflectionTestUtils.setField(this.controller, "platilloService", this.platillos);
        ReflectionTestUtils.setField(this.controller, "comboService", this.combos);
        ReflectionTestUtils.setField(this.controller, "periodoServicioRepository", this.periodos);
        ReflectionTestUtils.setField(this.controller, "pedidoRepository", this.pedidos);
        ReflectionTestUtils.setField(this.controller, "detallePedidoRepository", this.detalles);
        ReflectionTestUtils.setField(this.controller, "userRepository", this.usuarios);
    }

    private void publicar(String servicio, long idPeriodo) {
        LocalDate hoy = LocalDate.now();

        PeriodoServicio periodo = new PeriodoServicio();
        periodo.setId(idPeriodo);
        periodo.setFecha(hoy);
        periodo.setTipoServicio(servicio);

        Mockito.when(this.menus.pedidosHabilitados(hoy, servicio))
                .thenReturn(true);

        Mockito.when(this.periodos.findByFechaAndTipoServicio(hoy, servicio))
                .thenReturn(Optional.of(periodo));

        Mockito.when(this.periodos.findById(idPeriodo))
                .thenReturn(Optional.of(periodo));

        Platillo platillo = new Platillo();
        platillo.setId(1L);
        platillo.setNombre("Platillo");
        platillo.setPrecio(new BigDecimal("99.00"));
        platillo.setDisponibilidad(true);

        Mockito.when(this.platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(platillo));

        MenuPlatillo publicado = new MenuPlatillo();
        publicado.setDisponibilidad(true);
        publicado.setPrecioPublicado(new BigDecimal("35.00"));

        Mockito.when(this.menus.obtenerPlatilloDelMenu(hoy, servicio, 1L))
                .thenReturn(publicado);

        Combo combo = new Combo();
        combo.setId(2L);
        combo.setNombre("Combo");
        combo.setPrecio(new BigDecimal("199.00"));
        combo.setDisponibilidad(true);

        Mockito.when(this.combos.obtenerPorId(2L))
                .thenReturn(Optional.of(combo));

        Mockito.when(this.combos.obtenerComponentes(2L))
                .thenReturn(List.of(new ComboPlatillo(2L, 1L, 1)));

        MenuCombo publicadoCombo = new MenuCombo();
        publicadoCombo.setDisponibilidad(true);
        publicadoCombo.setPrecioPublicado(new BigDecimal("50.00"));

        Mockito.when(this.menus.obtenerComboDelMenu(hoy, servicio, 2L))
                .thenReturn(publicadoCombo);
    }

    private Map<String, Object> agregar(boolean combo) {
        return combo
                ? this.controller.agregarCombo(2L, "DESAYUNO", this.session)
                : this.controller.agregarAjax(1L, "DESAYUNO", this.session);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void usaPrecioActualDelCatalogoYConservaRespuestaAjax(boolean combo) {
        this.publicar("DESAYUNO", 10L);

        Map<String, Object> respuesta = this.agregar(combo);

        Assertions.assertEquals(true, respuesta.get("success"));
        Assertions.assertEquals(1, respuesta.get("count"));
        Assertions.assertEquals(1, respuesta.get("cantidad"));

        // Se utiliza el precio actual del catálogo, no el precio publicado.
        Assertions.assertEquals(
                combo ? 199.0 : 99.0,
                respuesta.get("total")
        );

        Assertions.assertEquals(respuesta.get("total"), respuesta.get("subtotal"));
        Assertions.assertEquals(false, respuesta.get("eliminado"));
        Assertions.assertEquals(10L, this.session.getAttribute("idPeriodoCarrito"));
        Assertions.assertEquals("DESAYUNO", this.session.getAttribute("tipoServicioCarrito"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void limitaAgregarYAumentarAVeinteUnidades(boolean combo) {
        this.publicar("DESAYUNO", 10L);

        for (int i = 0; i < 20; ++i) {
            Assertions.assertEquals(true, this.agregar(combo).get("success"));
        }

        Assertions.assertEquals(false, this.agregar(combo).get("success"));

        Map<String, Object> respuesta = combo
                ? this.controller.aumentarCombo(2L, this.session)
                : this.controller.aumentar(1L, this.session);

        Assertions.assertEquals(false, respuesta.get("success"));
        Assertions.assertEquals(20, respuesta.get("cantidad"));
        Assertions.assertEquals(20, respuesta.get("count"));
    }

    @Test
    void rechazaMezclarServicios() {
        this.publicar("DESAYUNO", 10L);
        this.agregar(false);

        this.publicar("ALMUERZO", 11L);

        Map<String, Object> respuesta =
                this.controller.agregarCombo(2L, "ALMUERZO", this.session);

        Assertions.assertEquals(false, respuesta.get("success"));
        Assertions.assertEquals(1, respuesta.get("count"));
        Assertions.assertEquals(10L, this.session.getAttribute("idPeriodoCarrito"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void restarUltimoProductoLiberaPeriodoYPermiteCambiarServicio(boolean combo) {
        this.publicar("DESAYUNO", 10L);
        this.agregar(combo);

        Map<String, Object> respuesta = combo
                ? this.controller.restarCombo(2L, this.session)
                : this.controller.restar(1L, this.session);

        Assertions.assertEquals(true, respuesta.get("success"));
        Assertions.assertEquals(true, respuesta.get("eliminado"));
        Assertions.assertEquals(0, respuesta.get("count"));

        Assertions.assertNull(this.session.getAttribute("idPeriodoCarrito"));
        Assertions.assertNull(this.session.getAttribute("tipoServicioCarrito"));
        Assertions.assertNull(this.session.getAttribute("fechaServicioCarrito"));

        this.publicar("ALMUERZO", 11L);

        Assertions.assertEquals(
                true,
                this.controller.agregarAjax(1L, "ALMUERZO", this.session).get("success")
        );
    }

    @Test
    void vaciarConservaMensajeYLiberaPeriodo() {
        this.publicar("DESAYUNO", 10L);
        this.agregar(false);

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();

        Assertions.assertEquals(
                "redirect:/carrito",
                this.controller.vaciar(this.session, flash)
        );

        Assertions.assertTrue(flash.getFlashAttributes().containsKey("mensaje"));

        Assertions.assertNull(this.session.getAttribute("idPeriodoCarrito"));
        Assertions.assertNull(this.session.getAttribute("tipoServicioCarrito"));
        Assertions.assertNull(this.session.getAttribute("fechaServicioCarrito"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aumentarRespetaCierreDelServicio(boolean combo) {
        this.publicar("DESAYUNO", 10L);
        this.agregar(combo);

        Mockito.when(this.menus.pedidosHabilitados(LocalDate.now(), "DESAYUNO"))
                .thenReturn(false);

        Map<String, Object> respuesta = combo
                ? this.controller.aumentarCombo(2L, this.session)
                : this.controller.aumentar(1L, this.session);

        Assertions.assertEquals(false, respuesta.get("success"));
        Assertions.assertEquals(1, respuesta.get("cantidad"));

        Mockito.verifyNoInteractions(this.pedidos, this.detalles);
    }

    @Test
    void confirmarGuardaPeriodoYPrecioActualDelCatalogoYLiberaCarrito() {
        this.publicar("DESAYUNO", 10L);

        this.agregar(false);
        this.agregar(true);

        Mockito.when(this.usuarios.findByUserName("alumno"))
                .thenReturn(Optional.of(new User(3L, "alumno", "", 1)));

        Mockito.when(this.pedidos.save(ArgumentMatchers.any(Pedido.class)))
                .thenAnswer(invocation -> {
                    Pedido pedido = invocation.getArgument(0);
                    pedido.setId(100L);
                    return pedido;
                });

        Assertions.assertEquals(
                "redirect:/mis-pedidos",
                this.controller.confirmar(
                        this.session,
                        new UsernamePasswordAuthenticationToken("alumno", ""),
                        new RedirectAttributesModelMap()
                )
        );

        ArgumentCaptor<Pedido> pedido = ArgumentCaptor.forClass(Pedido.class);

        Mockito.verify(this.pedidos).save(pedido.capture());

        Assertions.assertEquals(10L, pedido.getValue().getIdPeriodo());

        // 99.00 del platillo + 199.00 del combo.
        Assertions.assertEquals(
                new BigDecimal("298.00"),
                pedido.getValue().getTotal()
        );

        ArgumentCaptor<DetallePedido> detalle =
                ArgumentCaptor.forClass(DetallePedido.class);

        Mockito.verify(this.detalles, Mockito.times(2))
                .save(detalle.capture());

        Assertions.assertEquals(
                List.of(
                        new BigDecimal("99.00"),
                        new BigDecimal("199.00")
                ),
                detalle.getAllValues().stream()
                        .map(DetallePedido::getPrecioAplicado)
                        .toList()
        );

        Assertions.assertNull(this.session.getAttribute("idPeriodoCarrito"));

        Assertions.assertEquals(
                true,
                this.controller.restar(1L, this.session).get("eliminado")
        );
    }

    @Test
    void confirmarDetectaCambioDePrecioYSolicitaReconfirmacion() {
        this.publicar("DESAYUNO", 10L);
        this.agregar(false);

        // Cambiar el precio del catálogo de 99.00 a 120.00.
        Platillo platillo = new Platillo();
        platillo.setId(1L);
        platillo.setNombre("Platillo");
        platillo.setPrecio(new BigDecimal("120.00"));
        platillo.setDisponibilidad(true);

        Mockito.when(this.platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(platillo));

        RedirectAttributesModelMap flash =
                new RedirectAttributesModelMap();

        String resultado = this.controller.confirmar(
                this.session,
                new UsernamePasswordAuthenticationToken("alumno", ""),
                flash
        );

        // Debe regresar al carrito para solicitar reconfirmación.
        Assertions.assertEquals("redirect:/carrito", resultado);

        // El precio del carrito debe actualizarse.
        @SuppressWarnings("unchecked")
        List<mx.edu.iunis.eats.domain.CarritoItem> carrito =
                (List<mx.edu.iunis.eats.domain.CarritoItem>)
                        this.session.getAttribute("carrito");

        Assertions.assertEquals(
                new BigDecimal("120.00"),
                carrito.get(0).getPrecio()
        );

        // Todavía no debe guardar el pedido ni sus detalles.
        Mockito.verify(this.pedidos, Mockito.never())
                .save(ArgumentMatchers.any(Pedido.class));

        Mockito.verify(this.detalles, Mockito.never())
                .save(ArgumentMatchers.any(DetallePedido.class));

        // La sesión debe indicar que falta confirmar los nuevos precios.
        Assertions.assertEquals(
                true,
                this.session.getAttribute("confirmacionPreciosPendiente")
        );

        Assertions.assertTrue(
                flash.getFlashAttributes().containsKey("preciosCambiados")
        );
    }

    @Test
    void segundaConfirmacionGuardaPedidoConPrecioActualizado() {
        this.publicar("DESAYUNO", 10L);
        this.agregar(false);

        // El precio cambia de 99.00 a 120.00.
        Platillo platillo = new Platillo();
        platillo.setId(1L);
        platillo.setNombre("Platillo");
        platillo.setPrecio(new BigDecimal("120.00"));
        platillo.setDisponibilidad(true);

        Mockito.when(this.platillos.obtenerPorId(1L))
                .thenReturn(Optional.of(platillo));

        UsernamePasswordAuthenticationToken autenticacion =
                new UsernamePasswordAuthenticationToken("alumno", "");

        // PRIMER INTENTO: detecta el cambio de precio.
        RedirectAttributesModelMap primerFlash =
                new RedirectAttributesModelMap();

        String primerResultado = this.controller.confirmar(
                this.session,
                autenticacion,
                primerFlash
        );

        Assertions.assertEquals("redirect:/carrito", primerResultado);

        @SuppressWarnings("unchecked")
        List<mx.edu.iunis.eats.domain.CarritoItem> carrito =
                (List<mx.edu.iunis.eats.domain.CarritoItem>)
                        this.session.getAttribute("carrito");

        Assertions.assertEquals(
                new BigDecimal("120.00"),
                carrito.get(0).getPrecio()
        );

        // El primer intento no debe guardar el pedido.
        Mockito.verify(this.pedidos, Mockito.never())
                .save(ArgumentMatchers.any(Pedido.class));

        Mockito.verify(this.detalles, Mockito.never())
                .save(ArgumentMatchers.any(DetallePedido.class));

        // Preparar el usuario y el guardado del pedido.
        Mockito.when(this.usuarios.findByUserName("alumno"))
                .thenReturn(Optional.of(new User(3L, "alumno", "", 1)));

        Mockito.when(this.pedidos.save(ArgumentMatchers.any(Pedido.class)))
                .thenAnswer(invocation -> {
                    Pedido pedido = invocation.getArgument(0);
                    pedido.setId(101L);
                    return pedido;
                });

        // SEGUNDO INTENTO: el precio ya coincide con el catálogo.
        RedirectAttributesModelMap segundoFlash =
                new RedirectAttributesModelMap();

        String segundoResultado = this.controller.confirmar(
                this.session,
                autenticacion,
                segundoFlash
        );

        Assertions.assertEquals("redirect:/mis-pedidos", segundoResultado);

        // Comprobar que el pedido se guardó con el precio actualizado.
        ArgumentCaptor<Pedido> pedidoCaptor =
                ArgumentCaptor.forClass(Pedido.class);

        Mockito.verify(this.pedidos).save(pedidoCaptor.capture());

        Assertions.assertEquals(
                new BigDecimal("120.00"),
                pedidoCaptor.getValue().getTotal()
        );

        // Comprobar el precio aplicado al detalle.
        ArgumentCaptor<DetallePedido> detalleCaptor =
                ArgumentCaptor.forClass(DetallePedido.class);

        Mockito.verify(this.detalles)
                .save(detalleCaptor.capture());

        Assertions.assertEquals(
                new BigDecimal("120.00"),
                detalleCaptor.getValue().getPrecioAplicado()
        );

        // Comprobar que el carrito y los datos de sesión se limpiaron.
        Assertions.assertTrue(carrito.isEmpty());

        Assertions.assertNull(this.session.getAttribute("idPeriodoCarrito"));
        Assertions.assertNull(this.session.getAttribute("tipoServicioCarrito"));
        Assertions.assertNull(this.session.getAttribute("fechaServicioCarrito"));
        Assertions.assertNull(this.session.getAttribute("confirmacionPreciosPendiente"));
    }
}
