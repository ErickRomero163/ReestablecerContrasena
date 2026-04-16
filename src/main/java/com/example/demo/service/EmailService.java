package com.example.demo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mailFrom:no-reply@example.com}")
    private String mailFrom;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendPasswordResetEmail(String to, String resetLink) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(mailFrom);
        msg.setTo(to);
        msg.setSubject("Restablecimiento de contraseña");
        msg.setText(
            "Hola,\n\n" +
            "Se solicitó un restablecimiento de contraseña. Usa este enlace (expira en 15 minutos):\n\n" +
            resetLink + "\n\n" +
            "Si tú no solicitaste esto, ignora este mensaje.\n"
        );

        mailSender.send(msg);
    }
}