package com.socialpublisher.cloud.impl.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.socialpublisher.cloud.api.Operation;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import org.junit.jupiter.api.Test;

class DefinitionsTest {
    @Test
    void youTubeNeedsClientIdSecretAndScopeAndOffersVideoWithEveryOperation() {
        PlatformDefinition d = new YouTubeDefinition();
        assertThat(d.platform()).isEqualTo(PlatformType.YOUTUBE);
        assertThat(d.appConfigKeys()).containsExactly("client_id", "client_secret", "scope");
        assertThat(d.postTypes()).containsExactly(PostType.VIDEO);
        assertThat(d.operations()).containsExactly(Operation.PUBLISH, Operation.GET, Operation.LIST,
                Operation.CHANGE, Operation.DELETE);
    }

    @Test
    void linkedInNeedsItsTwoVersionHeadersAndOffersSevenPostTypesWithoutList() {
        PlatformDefinition d = new LinkedInDefinition();
        assertThat(d.platform()).isEqualTo(PlatformType.LINKEDIN);
        assertThat(d.appConfigKeys()).containsExactly("client_id", "client_secret", "scope", "Linkedin-Version",
                "X-Restli-Protocol-Version");
        assertThat(d.postTypes()).containsExactly(PostType.TEXT, PostType.IMAGE, PostType.VIDEO, PostType.DOCUMENT,
                PostType.ARTICLE, PostType.POLL, PostType.RESHARE);
        assertThat(d.operations()).containsExactly(Operation.PUBLISH, Operation.GET, Operation.CHANGE,
                Operation.DELETE);
    }

    @Test
    void instagramNeedsConfigIdAndApiVersionAndCannotChangeOrDelete() {
        PlatformDefinition d = new InstagramDefinition();
        assertThat(d.platform()).isEqualTo(PlatformType.INSTAGRAM);
        assertThat(d.appConfigKeys()).containsExactly("client_id", "client_secret", "config_id", "api_version");
        assertThat(d.postTypes()).containsExactly(PostType.IMAGE, PostType.REEL, PostType.CAROUSEL, PostType.STORY);
        assertThat(d.operations()).containsExactly(Operation.PUBLISH, Operation.GET, Operation.LIST);
    }

    @Test
    void everySupportedPlatformHasExactlyOneDefinition() {
        var all = java.util.List.of(new YouTubeDefinition(), new LinkedInDefinition(), new InstagramDefinition());
        assertThat(all).extracting(PlatformDefinition::platform).containsExactlyInAnyOrder(PlatformType.values());
    }

    @Test
    void everyDefinitionKeepsTheClientSecretOutOfThePublicKeysByNamingIt() {
        for (PlatformDefinition d : java.util.List.of(new YouTubeDefinition(), new LinkedInDefinition(),
                new InstagramDefinition())) {
            assertThat(d.appConfigKeys()).contains("client_id", "client_secret");
        }
    }
}
