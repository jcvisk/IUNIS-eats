
package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.IunisEatsApplication;

import mx.edu.iunis.eats.domain.CarritoItem;
import mx.edu.iunis.eats.domain.DetallePedido;
import mx.edu.iunis.eats.domain.MenuPlatillo;
import mx.edu.iunis.eats.domain.Pedido;
import mx.edu.iunis.eats.domain.PeriodoServicio;
import mx.edu.iunis.eats.domain.Platillo;
import mx.edu.iunis.eats.domain.User;

import mx.edu.iunis.eats.repository.DetallePedidoRepository;
import mx.edu.iunis.eats.repository.PedidoRepository;
import mx.edu.iunis.eats.repository.UserRepository;
import mx.edu.iunis.eats.repository.PeriodoServicioRepository;
import mx.edu.iunis.eats.repository.PlatilloRepository;

import mx.edu.iunis.eats.service.PlatilloService;
import mx.edu.iunis.eats.service.ComboService;
import mx.edu.iunis.eats.service.MenuService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.springframework.aop.support.AopUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(
        classes = IunisEatsApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.main.web-application-type=servlet",
                "spring.profiles.active=test",

                // Base de datos exclusiva para pruebas
                "spring.datasource.url=jdbc:h2:mem:iuniseats_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.datasource.username=sa",
                "spring.datasource.password=",

                // Configuración de Hibernate
                "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.show-sql=false",

                // Valores de prueba para VAPID
                "vapid.public-key=TEST_PUBLIC_KEY_123456789",
                "vapid.private-key=TEST_PRIVATE_KEY_123456789",
                "vapid.subject=mailto:test@example.com"
        }
)
class CarritoControllerTransactionTest {

    @Autowired
    private CarritoController controller;

    // Repositorio real de pedidos.
    @Autowired
    private PedidoRepository pedidoRepository;

    // Repositorio real de detalles, con capacidad de simular errores.
    @MockitoSpyBean
    private DetallePedidoRepository detallePedidoRepository;

    // Repositorio real de platillos.
    @Autowired
    private PlatilloRepository platilloRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private PeriodoServicioRepository periodoServicioRepository;

    // Servicio real para consultar y modificar el catálogo.
    @Autowired
    private PlatilloService platilloService;

    @MockitoBean
    private ComboService comboService;

    @MockitoBean
    private MenuService menuService;

    private MockHttpSession session;

    private Long idPlatillo;

    private final LocalDate fecha = LocalDate.now();

    @BeforeEach
    void setUp() {

        // Limpiar primero los detalles, después los pedidos
        // y finalmente los platillos.
        detallePedidoRepository.deleteAll();
        pedidoRepository.deleteAll();
        platilloRepository.deleteAll();

        // Crear una sesión de prueba.
        session = new MockHttpSession();

        // Preparar un periodo de servicio.
        PeriodoServicio periodo = mock(PeriodoServicio.class);

        when(periodo.getId()).thenReturn(10L);
        when(periodo.getFecha()).thenReturn(fecha);
        when(periodo.getTipoServicio()).thenReturn("DESAYUNO");

        when(periodoServicioRepository.findById(10L))
                .thenReturn(Optional.of(periodo));

        when(periodoServicioRepository.findByFechaAndTipoServicio(
                fecha, "DESAYUNO"))
                .thenReturn(Optional.of(periodo));

        when(menuService.pedidosHabilitados(fecha, "DESAYUNO"))
                .thenReturn(true);

        // Crear un platillo real en la base de datos H2.
        Platillo platillo = new Platillo();

        platillo.setNombre("Platillo");
        platillo.setDescripcion("Platillo de prueba");
        platillo.setPrecio(new BigDecimal("99.00"));
        platillo.setCategoria("DESAYUNO");
        platillo.setDisponibilidad(true);

        platillo = platilloService.guardar(platillo);

        // Obtener el ID generado por la base de datos.
        idPlatillo = platillo.getId();

        // Preparar la disponibilidad del platillo en el menú.
        MenuPlatillo menuPlatillo = mock(MenuPlatillo.class);

        when(menuPlatillo.getDisponibilidad()).thenReturn(true);

        when(menuService.obtenerPlatilloDelMenu(
                fecha, "DESAYUNO", idPlatillo))
                .thenReturn(menuPlatillo);

        // Preparar un usuario.
        User usuario = mock(User.class);

        when(usuario.getId()).thenReturn(3L);

        when(userRepository.findByUserName("alumno"))
                .thenReturn(Optional.of(usuario));

        // Crear el carrito de prueba.
        List<CarritoItem> carrito = new ArrayList<>();

        carrito.add(new CarritoItem(
                idPlatillo,
                "Platillo",
                new BigDecimal("99.00"),
                1
        ));

        session.setAttribute("carrito", carrito);
        session.setAttribute("idPeriodoCarrito", 10L);
        session.setAttribute("tipoServicioCarrito", "DESAYUNO");
        session.setAttribute("fechaServicioCarrito", fecha);
    }

    // Preparar la autenticación utilizada en las confirmaciones.
    private UsernamePasswordAuthenticationToken autenticacion() {

        return new UsernamePasswordAuthenticationToken("alumno", "");
    }

    // ---------------------------------------------------------
    // CRITERIO 12
    // Si falla el guardado de un detalle, se revierte el pedido
    // completo y se conserva el carrito.
    // ---------------------------------------------------------

    @Test
    void siFallaGuardarDetalleSeRevierteElPedidoYSeConservaElCarrito() {

        // Comprobar que Spring administra el controlador mediante proxy.
        assertTrue(
                AopUtils.isAopProxy(controller),
                "El controlador debe estar administrado por un proxy de Spring."
        );

        // Registrar los pedidos existentes.
        long pedidosAntes = pedidoRepository.count();

        // Simular un error al guardar el detalle.
        doThrow(new RuntimeException("Error al guardar el detalle"))
                .when(detallePedidoRepository)
                .save(any(DetallePedido.class));

        // Ejecutar la confirmación y esperar el error.
        assertThrows(
                RuntimeException.class,
                () -> controller.confirmar(
                        session,
                        autenticacion(),
                        new RedirectAttributesModelMap()
                )
        );

        // Verificar que se intentó guardar el detalle.
        verify(detallePedidoRepository, times(1))
                .save(any(DetallePedido.class));

        // Comprobar que el pedido fue revertido.
        assertEquals(
                pedidosAntes,
                pedidoRepository.count(),
                "El pedido debe revertirse cuando falla el guardado del detalle."
        );

        // Comprobar que el carrito continúa en la sesión.
        @SuppressWarnings("unchecked")
        List<CarritoItem> carrito =
                (List<CarritoItem>) session.getAttribute("carrito");

        assertNotNull(carrito);
        assertEquals(1, carrito.size());
        assertEquals(1, carrito.get(0).getCantidad());

        assertEquals(
                0,
                carrito.get(0).getPrecio()
                        .compareTo(new BigDecimal("99.00"))
        );

        // Comprobar que los datos del periodo siguen presentes.
        assertEquals(
                10L,
                session.getAttribute("idPeriodoCarrito")
        );

        assertEquals(
                "DESAYUNO",
                session.getAttribute("tipoServicioCarrito")
        );

        assertEquals(
                fecha,
                session.getAttribute("fechaServicioCarrito")
        );
    }

    // ---------------------------------------------------------
    // CRITERIO 13
    // Modificar el catálogo después de confirmar no altera
    // los precios ni los totales de pedidos existentes.
    // ---------------------------------------------------------

    @Test
    void modificarCatalogoDespuesDeConfirmarNoAlteraPedidoExistente() {

        long pedidosAntes = pedidoRepository.count();

        // Confirmar el pedido con el precio original: $99.00.
        controller.confirmar(
                session,
                autenticacion(),
                new RedirectAttributesModelMap()
        );

        // Comprobar que se creó un pedido.
        assertEquals(
                pedidosAntes + 1,
                pedidoRepository.count(),
                "Debe crearse un pedido correctamente."
        );

        // Recuperar el pedido realmente guardado en H2.
        List<Pedido> pedidos =
                pedidoRepository.findAllByOrderByFechaHoraDesc();

        assertFalse(pedidos.isEmpty());

        Pedido pedidoGuardado = pedidos.get(0);

        // Recuperar los detalles realmente guardados en H2.
        List<DetallePedido> detalles =
                detallePedidoRepository.findByIdPedido(
                        pedidoGuardado.getId()
                );

        assertEquals(
                1,
                detalles.size(),
                "El pedido debe tener un detalle guardado."
        );

        DetallePedido detalleGuardado = detalles.get(0);

        // Comprobar el precio y total originales.
        assertEquals(
                0,
                detalleGuardado.getPrecioAplicado()
                        .compareTo(new BigDecimal("99.00")),
                "El detalle debe conservar el precio aplicado al confirmar."
        );

        assertEquals(
                0,
                pedidoGuardado.getTotal()
                        .compareTo(new BigDecimal("99.00")),
                "El pedido debe conservar su total original."
        );

        // Recuperar el platillo real del catálogo.
        Platillo platilloActualizado = platilloRepository
                .findById(idPlatillo)
                .orElseThrow();

        // Modificar realmente el precio en H2.
        platilloActualizado.setPrecio(new BigDecimal("150.00"));

        platilloService.guardar(platilloActualizado);

        // Consultar nuevamente el catálogo.
        Platillo platilloActual = platilloRepository
                .findById(idPlatillo)
                .orElseThrow();

        // Comprobar que el precio del catálogo sí cambió.
        assertEquals(
                0,
                platilloActual.getPrecio()
                        .compareTo(new BigDecimal("150.00")),
                "El catálogo debe reflejar el nuevo precio."
        );

        // Volver a consultar el pedido y sus detalles en H2.
        Pedido pedidoDespues = pedidoRepository
                .findById(pedidoGuardado.getId())
                .orElseThrow();

        List<DetallePedido> detallesDespues =
                detallePedidoRepository.findByIdPedido(
                        pedidoGuardado.getId()
                );

        // El precio aplicado no debe cambiar.
        assertEquals(
                0,
                detallesDespues.get(0).getPrecioAplicado()
                        .compareTo(new BigDecimal("99.00")),
                "Modificar el precio del catálogo no debe modificar el detalle existente."
        );

        // El total del pedido tampoco debe cambiar.
        assertEquals(
                0,
                pedidoDespues.getTotal()
                        .compareTo(new BigDecimal("99.00")),
                "Modificar el precio del catálogo no debe modificar el total del pedido."
        );
    }

    // ---------------------------------------------------------
    // CRITERIO 14
    // Un carrito vacío no crea pedidos.
    // ---------------------------------------------------------

    @Test
    void carritoVacioNoCreaPedido() {

        // Registrar la cantidad de pedidos existentes.
        long pedidosAntes = pedidoRepository.count();

        // Vaciar el carrito.
        session.setAttribute("carrito", new ArrayList<CarritoItem>());

        // Intentar confirmar el carrito vacío.
        controller.confirmar(
                session,
                autenticacion(),
                new RedirectAttributesModelMap()
        );

        // Comprobar que no se creó ningún pedido.
        assertEquals(
                pedidosAntes,
                pedidoRepository.count(),
                "Un carrito vacío no debe generar pedidos."
        );

        // Comprobar que no se intentó guardar ningún detalle.
        verify(detallePedidoRepository, never())
                .save(any(DetallePedido.class));
    }
}
