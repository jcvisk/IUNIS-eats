package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.domain.DetallePedido;
import mx.edu.iunis.eats.domain.Pedido;
import mx.edu.iunis.eats.domain.Platillo;
import mx.edu.iunis.eats.repository.DetallePedidoRepository;
import mx.edu.iunis.eats.repository.PedidoRepository;
import mx.edu.iunis.eats.service.PlatilloService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.*;

@Controller
public class AdminPanelController {

    @Autowired
    private PlatilloService platilloService;

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private DetallePedidoRepository detallePedidoRepository;

    @GetMapping("/admin")
    public String panel(Model model) {
        model.addAttribute("pageTitle", "Panel");
        model.addAttribute("breadcrumb", "Panel / Vista general");
        model.addAttribute("pantallaActual", "panel");
        model.addAttribute("estadoTurno", "Turno Activo");

        // 1. Métricas
        model.addAttribute("pedidosPendientes", pedidoRepository.countByEstado("PENDIENTE"));
        model.addAttribute("enCocina", pedidoRepository.countByEstado("EN PREPARACION"));
        model.addAttribute("listos", pedidoRepository.countByEstado("LISTO"));
        model.addAttribute("platillosActivos", platilloService.obtenerTodos().size());

        // 2. Últimos 5 pedidos
        List<Pedido> todosPedidos = pedidoRepository.findAllByOrderByFechaHoraDesc();
        List<Pedido> ultimosPedidos = todosPedidos.stream().limit(5).toList();
        model.addAttribute("ultimosPedidos", ultimosPedidos);

        // 3. Gráfico (Top 4 más vendidos)
        List<DetallePedido> detalles = detallePedidoRepository.findAll();
        Map<String, Integer> ventasPorPlatillo = new HashMap<>();

        for (DetallePedido d : detalles) {
            Platillo p = platilloService.obtenerPorId(d.getIdPlatillo()).orElse(null);
            if (p != null) {
                ventasPorPlatillo.put(p.getNombre(), ventasPorPlatillo.getOrDefault(p.getNombre(), 0) + d.getCantidad());
            }
        }

        List<Map<String, Object>> topVentas = new ArrayList<>();
        int maxVentas = ventasPorPlatillo.values().stream().max(Integer::compare).orElse(1);

        ventasPorPlatillo.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(4)
                .forEach(entry -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("nombre", entry.getKey());
                    item.put("cantidad", entry.getValue());
                    // Calculamos el porcentaje de la barra (mínimo 10% para que se vea)
                    item.put("porcentaje", Math.max(10, (entry.getValue() * 100) / maxVentas));
                    topVentas.add(item);
                });

        model.addAttribute("topVentas", topVentas);

        return "admin/panel";
    }
}