package com.socialpublisher.cloud.rest;

import com.socialpublisher.cloud.api.PlatformDescriptor;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformService;
import com.socialpublisher.cloud.rest.base.api.PlatformApi;
import com.socialpublisher.cloud.rest.base.model.PlatformRegistrationRequest;
import com.socialpublisher.cloud.rest.base.model.PlatformResponse;
import com.socialpublisher.cloud.rest.base.model.PlatformStatusRequest;
import com.socialpublisher.cloud.rest.base.model.PlatformUpdateRequest;
import com.socialpublisher.cloud.rest.base.model.SupportedPlatform;
import com.socialpublisher.cloud.rest.base.model.Platform;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PlatformRegistrationController implements PlatformApi {
    private final PlatformService platformService;

    public PlatformRegistrationController(PlatformService platformService) {
        this.platformService = platformService;
    }

    @Override
    public ResponseEntity<PlatformResponse> registerPlatform(PlatformRegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(Models.platform(
                platformService.register(Models.type(request.getPlatform()), request.getAppConfig())));
    }

    @Override
    public ResponseEntity<List<PlatformResponse>> listPlatforms() {
        return ResponseEntity.ok(platformService.list().stream().map(Models::platform).toList());
    }

    @Override
    public ResponseEntity<List<SupportedPlatform>> listSupportedPlatforms() {
        return ResponseEntity.ok(platformService.listSupported().stream().map(Models::supported).toList());
    }

    @Override
    public ResponseEntity<PlatformResponse> getPlatformByName(Platform platform) {
        return ok(platformService.getByName(Models.type(platform)));
    }

    @Override
    public ResponseEntity<PlatformResponse> getPlatform(UUID id) {
        return ok(platformService.get(id));
    }

    @Override
    public ResponseEntity<PlatformResponse> updatePlatform(UUID id, PlatformUpdateRequest request) {
        return ok(platformService.update(id, request.getAppConfig()));
    }

    @Override
    public ResponseEntity<PlatformResponse> setPlatformStatus(UUID id, PlatformStatusRequest request) {
        return ok(platformService.setStatus(id, request.getEnabled(), request.getMessage()));
    }

    @Override
    public ResponseEntity<Void> deletePlatform(UUID id) {
        platformService.delete(id);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<PlatformResponse> ok(PlatformRegistration registration) {
        return ResponseEntity.ok(Models.platform(registration));
    }
}
