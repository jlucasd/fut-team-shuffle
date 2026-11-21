package com.gavioesfc.sorteio.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** Sends the "Esqueci minha senha" e-mail to the single configured address. */
@Component
public class PasswordResetMailer {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetMailer.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String host;
    private final String from;
    private final String to;

    public PasswordResetMailer(ObjectProvider<JavaMailSender> mailSender,
                               @Value("${spring.mail.host:}") String host,
                               @Value("${app.auth.reset.from:}") String from,
                               @Value("${app.auth.reset.email}") String to) {
        this.mailSender = mailSender;
        this.host = host;
        this.from = from;
        this.to = to;
    }

    public boolean isConfigured() {
        return !host.isBlank() && mailSender.getIfAvailable() != null;
    }

    public String getRecipient() {
        return to;
    }

    /** "jlucasd01@gmail.com" → "jl•••@gmail.com" (shown on the login screen). */
    public String getMaskedRecipient() {
        int at = to.indexOf('@');
        if (at <= 0) {
            return "•••";
        }
        String local = to.substring(0, at);
        String visible = local.substring(0, Math.min(2, local.length()));
        return visible + "•••" + to.substring(at);
    }

    public void sendResetLink(String link, Duration validity) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(to);
        if (!from.isBlank()) {
            message.setFrom(from);
        }
        message.setSubject("Gaviões FC: redefinir senha");
        message.setText("""
                Olá!

                Recebemos um pedido para redefinir a senha do Gaviões FC Sorteio.

                Abra o link abaixo para escolher uma nova senha. Ele vale por %d minutos e só pode ser usado uma vez:

                %s

                Se não foi você, ignore este e-mail: a senha atual continua valendo.
                """.formatted(validity.toMinutes(), link));
        mailSender.getObject().send(message);
        log.info("E-mail de redefinição de senha enviado para {}.", getMaskedRecipient());
    }
}
