package cl.duoc.talleres360.admin.config;

import cl.duoc.talleres360.admin.productor.ManejadorMensajesNoEntregados;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Beans de infraestructura del administrador (guía 2.3.1, "RabbitAdminConfig"):
 * <ul>
 *   <li>{@link RabbitAdmin}: crea y elimina colas, exchanges y bindings por AMQP.</li>
 *   <li>RestClient de la API HTTP de management: solo lectura (listados y nodos del clúster).</li>
 *   <li>DLX + DLQ de no enrutables: destino de los mensajes de prueba que no llegan a ninguna cola.</li>
 * </ul>
 */
@Configuration
@EnableConfigurationProperties(MensajeriaProperties.class)
public class RabbitAdminConfig {

    private final MensajeriaProperties props;

    public RabbitAdminConfig(MensajeriaProperties props) {
        this.props = props;
    }

    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        return new RabbitAdmin(connectionFactory);
    }

    @Bean
    public RestClient managementRestClient(RestClient.Builder builder) {
        var m = props.management();
        String credenciales = Base64.getEncoder()
                .encodeToString((m.username() + ":" + m.password()).getBytes(StandardCharsets.UTF_8));
        return builder
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + credenciales)
                .build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(props.exchanges().deadLetter()).durable(true).build();
    }

    @Bean
    public Queue colaNoEnrutables() {
        return QueueBuilder.durable(props.colas().noEnrutables().nombre())
                .quorum()
                .ttl((int) props.politica().dlqTtlMs())
                .maxLength(props.politica().dlqMaxLength())
                .build();
    }

    @Bean
    public Binding bindingNoEnrutables() {
        return BindingBuilder.bind(colaNoEnrutables()).to(deadLetterExchange())
                .with(props.routingKeys().noEnrutable());
    }

    @Bean
    public RabbitTemplateCustomizer confirmacionesDePublicacion(ManejadorMensajesNoEntregados manejador) {
        return template -> {
            template.setConfirmCallback(manejador);
            template.setReturnsCallback(manejador);
        };
    }
}
