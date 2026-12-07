package mx.edu.iunis.eats.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${MAIL_USERNAME}")
    private String remitente;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void enviarCodigoOtp(String correoDestino, String codigo) {
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(correoDestino);
        mensaje.setSubject("Código de verificación - Abarrotes IUNIS");
        mensaje.setText("Hola,\n\nTu código de verificación institucional para Abarrotes IUNIS es: " + codigo
                + "\nEste código expira en 15 minutos.\n\nSi no solicitaste este registro, ignora este mensaje.");
        mailSender.send(mensaje);
    }
}