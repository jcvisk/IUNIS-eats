package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.domain.CarritoItem;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

@ControllerAdvice
public class CarritoModelAdvice {

    @ModelAttribute("cantidadCarrito")
    public int cantidadCarrito(HttpSession session) {
        @SuppressWarnings("unchecked")
        List<CarritoItem> carrito =
                (List<CarritoItem>) session.getAttribute("carrito");

        if (carrito == null) {
            return 0;
        }

        return carrito.stream()
                .mapToInt(CarritoItem::getCantidad)
                .sum();
    }
}