package com.socialpublisher.cloud.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DomainTest {

    @Test
    void platformNamesIgnoreCaseAndUnknownOnesAreRejected() {
        assertThat(PlatformType.from("youTube")).isEqualTo(PlatformType.YOUTUBE);
        assertThatThrownBy(() -> PlatformType.from("spotify")).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void accountExpiresOnlyWhenItCannotBeRenewed() {
        Instant past = Instant.now().minusSeconds(60);
        assertThat(account(past, false).status()).isEqualTo(AccountStatus.EXPIRED);
        assertThat(account(past, true).status()).isEqualTo(AccountStatus.CONNECTED);
        assertThat(account(null, false).status()).isEqualTo(AccountStatus.CONNECTED);
    }

    private static Account account(Instant expiresAt, boolean renewable) {
        return new Account(UUID.randomUUID(), PlatformType.YOUTUBE, "id", null, "name", null, List.of(),
                Instant.now(), expiresAt, renewable, Instant.now(), Instant.now());
    }
}
