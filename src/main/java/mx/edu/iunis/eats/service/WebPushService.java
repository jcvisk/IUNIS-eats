package mx.edu.iunis.eats.service;

import mx.edu.iunis.eats.domain.PushSubscription;
import mx.edu.iunis.eats.repository.PushSubscriptionRepository;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.GeneralSecurityException;

@Service
public class WebPushService {

    @Value("${vapid.public-key}")
    private String publicKey;

    @Value("${vapid.private-key}")
    private String privateKey;

    @Value("${vapid.subject}")
    private String subject;

    @Autowired
    private PushSubscriptionRepository subscriptionRepo;

    private PushService pushService;

    // Inicializamos el servicio con las llaves VAPID
    private PushService getPushService() throws GeneralSecurityException {
        if (pushService == null) {
            pushService = new PushService(publicKey, privateKey, subject);
        }
        return pushService;
    }

    public void sendNotification(PushSubscription sub, String payload) {
        try {
            Notification notification = new Notification(sub.getEndpoint(), sub.getP256dh(), sub.getAuth(), payload);
            getPushService().send(notification);
            System.out.println(" Push enviado a: " + sub.getEndpoint().substring(0, 30) + "...");
        } catch (Exception e) {
            String error = e.getMessage();
            System.out.println("Error enviando push: " + error);

            // Si la suscripción caducó (410 Gone o 404 Not Found), la borramos de la BD
            if (error != null && (error.contains("410") || error.contains("404"))) {
                subscriptionRepo.deleteByEndpoint(sub.getEndpoint());
                System.out.println("🗑️ Suscripción caducada eliminada.");
            }
        }
    }
}