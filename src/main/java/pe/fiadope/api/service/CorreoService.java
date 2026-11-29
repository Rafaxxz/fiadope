package pe.fiadope.api.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import pe.fiadope.api.config.AppProperties;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Envío de correos (código MFA y estados de cuenta).
 * Con BREVO_API_KEY usa la API HTTPS de Brevo (sirve en hostings que bloquean SMTP, como Render free);
 * si no, usa SMTP; sin ninguno, solo deja constancia en el log.
 */
@Slf4j
@Service
public class CorreoService {

    private static final String BREVO_URL = "https://api.brevo.com/v3/smtp/email";

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String host;
    private final String remitente;
    private final String brevoApiKey;
    private final ObjectMapper objectMapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public CorreoService(ObjectProvider<JavaMailSender> mailSender, @Value("${spring.mail.host:}") String host,
                         @Value("${app.mail.brevo-api-key:}") String brevoApiKey, AppProperties props,
                         ObjectMapper objectMapper) {
        this.mailSender = mailSender;
        this.host = host;
        this.remitente = props.mail().remitente();
        this.brevoApiKey = brevoApiKey;
        this.objectMapper = objectMapper;
    }

    private boolean usaBrevo() {
        return brevoApiKey != null && !brevoApiKey.isBlank();
    }

    private boolean usaSmtp() {
        return host != null && !host.isBlank() && mailSender.getIfAvailable() != null;
    }

    public boolean habilitado() {
        return usaBrevo() || usaSmtp();
    }

    public void enviar(String para, String asunto, String html, byte[] adjunto, String nombreAdjunto) {
        if (!habilitado()) {
            log.info("[correo simulado] para={} asunto='{}'", para, asunto);
            return;
        }
        try {
            if (usaBrevo()) {
                enviarBrevo(para, asunto, html, adjunto, nombreAdjunto);
            } else {
                enviarSmtp(para, asunto, html, adjunto, nombreAdjunto);
            }
        } catch (Exception e) {
            log.error("No se pudo enviar el correo a {}: {}", para, e.getMessage());
        }
    }

    private void enviarBrevo(String para, String asunto, String html, byte[] adjunto, String nombreAdjunto) throws Exception {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("sender", Map.of("name", "FiadoPe", "email", remitente));
        cuerpo.put("to", List.of(Map.of("email", para)));
        cuerpo.put("subject", asunto);
        cuerpo.put("htmlContent", html);
        if (adjunto != null) {
            List<Map<String, String>> adjuntos = new ArrayList<>();
            adjuntos.add(Map.of("name", nombreAdjunto, "content", Base64.getEncoder().encodeToString(adjunto)));
            cuerpo.put("attachment", adjuntos);
        }
        HttpRequest req = HttpRequest.newBuilder(URI.create(BREVO_URL))
                .timeout(Duration.ofSeconds(20))
                .header("api-key", brevoApiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(cuerpo)))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 300) {
            throw new IllegalStateException("Brevo respondió " + res.statusCode() + ": " + res.body());
        }
        log.info("Correo enviado a {} por Brevo", para);
    }

    private void enviarSmtp(String para, String asunto, String html, byte[] adjunto, String nombreAdjunto) throws Exception {
        var sender = mailSender.getObject();
        var msg = sender.createMimeMessage();
        var helper = new MimeMessageHelper(msg, adjunto != null, "UTF-8");
        helper.setFrom(remitente);
        helper.setTo(para);
        helper.setSubject(asunto);
        helper.setText(html, true);
        if (adjunto != null) {
            helper.addAttachment(nombreAdjunto, new org.springframework.core.io.ByteArrayResource(adjunto));
        }
        sender.send(msg);
    }

    public void enviarCodigoMfa(String para, String nombre, String codigo) {
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:480px">
                  <h2 style="color:#b90064">FiadoPe · Código de verificación</h2>
                  <p>Hola %s, tu código para ingresar es:</p>
                  <p style="font-size:32px;font-weight:900;letter-spacing:8px;background:#fde400;padding:12px;text-align:center">%s</p>
                  <p>Vence en 5 minutos. Si no fuiste tú, cambia tu contraseña.</p>
                </div>""".formatted(nombre, codigo);
        enviar(para, "Tu código de acceso a FiadoPe", html, null, null);
        if (!habilitado()) {
            log.info("[MFA] código para {}: {}", para, codigo);
        }
    }
}
