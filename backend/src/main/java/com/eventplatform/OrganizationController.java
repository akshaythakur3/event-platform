package com.eventplatform;

import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/organization")
class OrganizationController {
    private final OrganizationService organizationService;
    private final LocalImageStorage imageStorage;

    OrganizationController(OrganizationService organizationService, LocalImageStorage imageStorage) {
        this.organizationService = organizationService;
        this.imageStorage = imageStorage;
    }

    @PutMapping(value = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ApiDtos.OrganizationLogoResponse uploadLogo(Authentication authentication,
                                                 @RequestPart("file") MultipartFile file) {
        Long organizationId = (Long) authentication.getPrincipal();
        String logoUrl = imageStorage.storeOrganizationLogo(organizationId, file);
        String previousUrl = organizationService.updateLogo(organizationId, logoUrl);
        imageStorage.deleteOrganizationLogo(organizationId, previousUrl);
        return new ApiDtos.OrganizationLogoResponse(logoUrl);
    }
}
