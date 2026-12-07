package mx.edu.iunis.eats.controller;

import mx.edu.iunis.eats.domain.PushSubscription;
import mx.edu.iunis.eats.domain.User;
import mx.edu.iunis.eats.repository.PushSubscriptionRepository;
import mx.edu.iunis.eats.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/push")
public class PushSubscriptionController {

    @Autowired
    private PushSubscriptionRepository subscriptionRepo;

    @Autowired
    private UserRepository userRepo;

    @PostMapping("/subscribe")
    public ResponseEntity<?> subscribe(@RequestBody SubscriptionRequest request, Authentication authentication) {
        // 1. Validar que el usuario esté logueado
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        // 2. Buscar al usuario en la BD
        User user = userRepo.findByUserName(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));

        // 3. Buscar si la suscripción ya existe o crear una nueva
        PushSubscription sub = subscriptionRepo.findByEndpoint(request.endpoint())
                .orElseGet(PushSubscription::new);

        sub.setEndpoint(request.endpoint());
        sub.setP256dh(request.keys().p256dh());
        sub.setAuth(request.keys().auth());
        sub.setUser(user);

        // 4. Guardar en la BD
        subscriptionRepo.save(sub);

        return ResponseEntity.ok().build();
    }

    // --- DTOs (Records) para recibir el JSON del navegador ---
    public record SubscriptionRequest(String endpoint, Keys keys) {}
    public record Keys(String p256dh, String auth) {}
}