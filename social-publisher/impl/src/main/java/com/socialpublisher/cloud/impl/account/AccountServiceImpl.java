package com.socialpublisher.cloud.impl.account;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.AccountService;
import com.socialpublisher.cloud.api.ConflictException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.impl.upload.UploadRepository;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountServiceImpl implements AccountService {
    private static final Logger log = LoggerFactory.getLogger(AccountServiceImpl.class);
    private final AccountRepository accounts;
    private final UploadRepository uploads;

    public AccountServiceImpl(AccountRepository accounts, UploadRepository uploads) {
        this.accounts = accounts;
        this.uploads = uploads;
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
    @Transactional
    public void disconnect(UUID id) {
        Account account = get(id);
        if (uploads.hasActive(id)) {
            throw new ConflictException("An upload is still running for this account. Wait until it is finished");
        }
        uploads.deleteByAccount(id);
        accounts.deleteById(id);
        log.info("Disconnected {} account {}", account.platform(), id);
    }
}
