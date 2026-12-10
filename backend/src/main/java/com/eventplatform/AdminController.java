package com.eventplatform;

import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
class AdminController {
    private final AdminService adminService;

    AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/overview")
    ApiDtos.AdminOverview overview() {
        return adminService.overview();
    }

    @GetMapping("/organizations")
    List<ApiDtos.AdminOrganization> organizations() {
        return adminService.organizations();
    }

    @PatchMapping("/organizations/{id}/status")
    ApiDtos.AdminOrganization organizationStatus(@PathVariable Long id,
                                                   @RequestBody ApiDtos.OrganizationStatusRequest request) {
        return adminService.setOrganizationActive(id, request.active());
    }

    @GetMapping("/events")
    List<ApiDtos.AdminEvent> events() {
        return adminService.events();
    }

    @PatchMapping("/events/{id}/state")
    ApiDtos.AdminEvent eventState(@PathVariable Long id, @RequestBody ApiDtos.AdminEventStatusRequest request) {
        return adminService.setEventState(id, request.published(), request.closed(), request.cancelled());
    }
}
