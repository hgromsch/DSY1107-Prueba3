package cl.duoc.talleres360.admin.cliente;

import cl.duoc.talleres360.admin.config.MensajeriaProperties;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.List;
import java.util.stream.StreamSupport;

/**
 * Cliente de solo lectura de la API HTTP del plugin rabbitmq_management
 * (vhost "/" = %2F). Solo lo usa RabbitAdminService.
 *
 * Las URIs se arman a mano (URI.create): con una plantilla, RestClient
 * codificaría el "%" de %2F como %252F y la API respondería 404.
 */
@Component
public class RabbitManagementClient {

    private static final String VHOST = "%2F";

    private final RestClient restClient;
    private final String baseUrl;

    public RabbitManagementClient(RestClient managementRestClient, MensajeriaProperties props) {
        this.restClient = managementRestClient;
        this.baseUrl = props.management().url().replaceAll("/+$", "");
    }

    public List<JsonNode> colas() {
        return lista("/api/queues/" + VHOST);
    }

    public List<JsonNode> exchanges() {
        return lista("/api/exchanges/" + VHOST);
    }

    public List<JsonNode> bindings() {
        return lista("/api/bindings/" + VHOST);
    }

    public List<JsonNode> nodos() {
        return lista("/api/nodes");
    }

    public JsonNode overview() {
        return restClient.get().uri(uri("/api/overview")).retrieve().body(JsonNode.class);
    }

    public boolean existeExchange(String nombre) {
        return existe("/api/exchanges/" + VHOST + "/" + nombre);
    }

    private boolean existe(String ruta) {
        return restClient.get().uri(uri(ruta)).exchange((req, res) -> {
            HttpStatusCode status = res.getStatusCode();
            if (status.value() == 404) {
                return false;
            }
            if (status.is2xxSuccessful()) {
                return true;
            }
            throw new IllegalStateException("La API de management respondió " + status.value() + " para " + ruta);
        });
    }

    private List<JsonNode> lista(String ruta) {
        JsonNode cuerpo = restClient.get().uri(uri(ruta)).retrieve().body(JsonNode.class);
        if (cuerpo == null || !cuerpo.isArray()) {
            return List.of();
        }
        return StreamSupport.stream(cuerpo.spliterator(), false).toList();
    }

    private URI uri(String ruta) {
        return URI.create(baseUrl + ruta);
    }
}
