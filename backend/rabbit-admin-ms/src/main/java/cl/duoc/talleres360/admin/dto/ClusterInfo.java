package cl.duoc.talleres360.admin.dto;

import java.util.List;

public record ClusterInfo(String nombreCluster, String versionRabbitMq, List<NodoInfo> nodos) {
}
