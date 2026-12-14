package com.socialpublisher.cloud.rest;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.AccountOperations;
import com.socialpublisher.cloud.api.Platform;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Login", description = "Open these in the browser address bar, not from Swagger's Execute button")
@SecurityRequirements
public class ConnectController {
    private final AccountOperations accounts;

    public ConnectController(AccountOperations accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/connect/{platform}")
    @Operation(summary = "Redirect to the platform's login page (youtube, linkedin, instagram)")
    public ResponseEntity<Void> connect(@PathVariable String platform) {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(accounts.startLogin(Platform.from(platform)))).build();
    }

    @GetMapping("/callback/{platform}")
    @Operation(summary = "OAuth callback: stores the encrypted tokens")
    public Account callback(@PathVariable String platform, @RequestParam String code, @RequestParam String state) {
        return accounts.finishLogin(Platform.from(platform), code, state);
    }
}
