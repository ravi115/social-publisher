package com.socialpublisher.cloud.rest;

import com.socialpublisher.cloud.api.AccountService;
import com.socialpublisher.cloud.rest.base.api.AccountApi;
import com.socialpublisher.cloud.rest.base.model.AccountResponse;
import com.socialpublisher.cloud.rest.base.model.Platform;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController implements AccountApi {
    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @Override
    public ResponseEntity<List<AccountResponse>> listAccounts(Platform platform) {
        return ResponseEntity.ok(accountService.list(Models.type(platform)).stream().map(Models::account).toList());
    }

    @Override
    public ResponseEntity<AccountResponse> getAccount(UUID id) {
        return ResponseEntity.ok(Models.account(accountService.get(id)));
    }

    @Override
    public ResponseEntity<Void> disconnectAccount(UUID id) {
        accountService.disconnect(id);
        return ResponseEntity.noContent().build();
    }
}
