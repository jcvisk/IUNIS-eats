package mx.edu.iunis.eats.service;

import mx.edu.iunis.eats.domain.PedidoEstadoEvent;
import mx.edu.iunis.eats.domain.PushSubscription;
import mx.edu.iunis.eats.repository.PushSubscriptionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

@Component
public class PedidoEstadoListener {

    @Autowired
    private WebPushService webPushService;

    @Autowired
    private PushSubscriptionRepository subscriptionRepo;

    // Se ejecuta SOLO si la transacción de guardar el pedido fue exitosa
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPedidoEstadoCambiado(PedidoEstadoEvent event) {
        List<PushSubscription> subs = subscriptionRepo.findByUserId(event.getUsuarioId());

        String mensaje = "Tu pedido #" + event.getPedidoId() + " ha cambiado al estado: " + event.getNuevoEstado();

        for (PushSubscription sub : subs) {
            webPushService.sendNotification(sub, mensaje);
        }
    }
}