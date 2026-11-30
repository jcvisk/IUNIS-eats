package mx.edu.iunis.eats.controller.home;

import mx.edu.iunis.eats.domain.Pedido;
import mx.edu.iunis.eats.domain.User;
import mx.edu.iunis.eats.repository.PedidoRepository;
import mx.edu.iunis.eats.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import java.util.List;
import java.util.Optional;

@Controller
public class HomeController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PedidoRepository pedidoRepository;

    @GetMapping("/")
    public String showHome(Model model, Authentication authentication) {
        if (authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_CAFETERIA_STAFF"))) {
            return "redirect:/admin";
        }
        // 2. Lógica nueva para el estudiante
        model.addAttribute("appName", "IUNIS Eats");

        if (authentication != null && authentication.isAuthenticated()) {
            String username = authentication.getName();
            Optional<User> userOpt = userRepository.findByUserName(username);

            if (userOpt.isPresent()) {
                User user = userOpt.get();
                model.addAttribute("nombreUsuario", user.getUserName());

                // Buscamos si tiene algún pedido que NO esté entregado o rechazado
                List<Pedido> pedidos = pedidoRepository.findByIdUsuarioOrderByFechaHoraDesc(user.getId());

                Pedido pedidoActivo = pedidos.stream()
                        .filter(p -> !p.getEstado().equals("ENTREGADO") && !p.getEstado().equals("RECHAZADO"))
                        .findFirst()
                        .orElse(null);

                model.addAttribute("pedidoActivo", pedidoActivo);
            }
        }

        return "home";
    }
}

