package com.socialpublisher.cloud.api;

import java.util.List;
import java.util.UUID;

public interface AccountService {
    /** All accounts, or those of one platform when platform is not null. */
    List<Account> list(PlatformType platform);

    Account get(UUID id);

    void disconnect(UUID id);
}
