package com.socialpublisher.cloud.api;

import java.util.List;
import java.util.UUID;

public interface AccountOperations {
    List<Account> list();

    /** Returns the platform login page to redirect to. */
    String startLogin(Platform platform);

    Account finishLogin(Platform platform, String code, String state);

    void disconnect(UUID accountId);
}
