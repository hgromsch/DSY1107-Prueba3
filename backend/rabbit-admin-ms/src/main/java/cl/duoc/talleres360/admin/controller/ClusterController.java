package cl.duoc.talleres360.admin.controller;

import cl.duoc.talleres360.admin.dto.ClusterInfo;
import cl.duoc.talleres360.admin.service.RabbitAdminService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/admin/cluster — nombre del clúster, versión y estado de cada nodo. */
@RestController
@PreAuthorize("hasAuthority('SCOPE_mensajeria/admin')")
public class ClusterController {

    private final RabbitAdminService adminService;

    public ClusterController(RabbitAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/api/admin/cluster")
    public ClusterInfo cluster() {
        return adminService.cluster();
    }
}
