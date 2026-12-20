package com.socialpublisher.cloud.impl.upload;

import static org.assertj.core.api.Assertions.assertThat;

import com.socialpublisher.cloud.impl.config.UploadProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class RetryPolicyTest {
    private final RetryPolicy policy = new RetryPolicy(new UploadProperties(null, null, null, null, null, null, null, null));

    @Test
    void delaysAreTenThirtyNinetySecondsThenFourAndAHalfThenThirteenAndAHalfMinutes() {
        assertThat(policy.delayAfter(1)).isEqualTo(Duration.ofSeconds(10));
        assertThat(policy.delayAfter(2)).isEqualTo(Duration.ofSeconds(30));
        assertThat(policy.delayAfter(3)).isEqualTo(Duration.ofSeconds(90));
        assertThat(policy.delayAfter(4)).isEqualTo(Duration.ofMinutes(4).plusSeconds(30));
        assertThat(policy.delayAfter(5)).isEqualTo(Duration.ofMinutes(13).plusSeconds(30));
    }

    @Test
    void sixthFailureIsFinalSoThereIsNoDelay() {
        assertThat(policy.delayAfter(6)).isNull();
        assertThat(policy.delayAfter(100)).isNull();
    }

    @Test
    void zeroOrNegativeFailureCountGivesNoDelay() {
        assertThat(policy.delayAfter(0)).isNull();
        assertThat(policy.delayAfter(-1)).isNull();
    }
}
