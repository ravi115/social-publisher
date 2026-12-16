package com.socialpublisher.cloud.impl.account;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.AccountService;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformType;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AccountServiceImpl implements AccountService {
    private static final Logger log = LoggerFactory.getLogger(AccountServiceImpl.class);
    private final AccountRepository accounts;

    public AccountServiceImpl(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public List<Account> list(PlatformType platform) {
        return accounts.findAll(platform);
    }

    @Override
    public Account get(UUID id) {
        return accounts.findById(id).orElseThrow(() -> new NotFoundException("No account " + id));
    }

    @Override
    public void disconnect(UUID id) {
        Account account = get(id);
        accounts.deleteById(id);
        log.info("Disconnected {} account {}", account.platform(), id);
    }
}
