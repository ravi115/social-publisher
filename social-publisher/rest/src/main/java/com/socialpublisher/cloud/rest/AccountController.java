package com.socialpublisher.cloud.rest;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.AccountOperations;
import com.socialpublisher.cloud.api.Platform;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Accounts")
public class AccountController {
    private final AccountOperations accounts;

    public AccountController(AccountOperations accounts) {
        this.accounts = accounts;
    }

    public record TokenBody(@NotBlank String accessToken) {
    }

    @GetMapping
    public List<Account> list() {
        return accounts.list();
    }

    @PutMapping("/{platform}/token")
    public Account connectWithToken(@PathVariable String platform, @Valid @RequestBody TokenBody body) {
        return accounts.connectWithToken(Platform.from(platform), body.accessToken());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(@PathVariable UUID id) {
        accounts.disconnect(id);
    }
}
