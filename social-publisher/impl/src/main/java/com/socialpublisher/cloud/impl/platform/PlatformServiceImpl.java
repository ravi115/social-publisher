package com.socialpublisher.cloud.impl.platform;

import com.socialpublisher.cloud.api.ConflictException;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformDescriptor;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformService;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.impl.account.AccountRepository;
import com.socialpublisher.cloud.impl.signin.OAuthStateRepository;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlatformServiceImpl implements PlatformService {
    private static final Logger log = LoggerFactory.getLogger(PlatformServiceImpl.class);
    private static final String SECRET_KEY = "client_secret";

    private final PlatformRepository platforms;
    private final AccountRepository accounts;
    private final OAuthStateRepository states;
    private final Map<PlatformType, PlatformDefinition> definitions;

    public PlatformServiceImpl(PlatformRepository platforms, AccountRepository accounts, OAuthStateRepository states,
                               List<PlatformDefinition> definitions) {
        this.platforms = platforms;
        this.accounts = accounts;
        this.states = states;
        this.definitions = definitions.stream()
                .collect(Collectors.toMap(PlatformDefinition::platform, Function.identity()));
    }

    @Override
    public PlatformRegistration register(PlatformType platform, Map<String, String> appConfig) {
        requireKeys(definitions.get(platform), appConfig);
        if (platforms.findByPlatform(platform).isPresent()) {
            throw new ConflictException(platform + " is already registered");
        }
        PlatformRegistration saved = platforms.insert(platform, appConfig);
        log.info("Registered {} as {}", platform, saved.id());
        return withoutSecret(saved);
    }

    @Override
    public List<PlatformRegistration> list() {
        return platforms.findAll().stream().map(this::withoutSecret).toList();
    }

    @Override
    public List<PlatformDescriptor> listSupported() {
        Map<PlatformType, PlatformRegistration> registered = platforms.findAll().stream()
                .collect(Collectors.toMap(PlatformRegistration::platform, Function.identity()));
        return Arrays.stream(PlatformType.values()).map(type -> {
            PlatformDefinition definition = definitions.get(type);
            PlatformRegistration r = registered.get(type);
            return new PlatformDescriptor(type, r != null, r == null ? null : r.enabled(),
                    r == null ? null : r.statusMessage(), definition.appConfigKeys(), definition.postTypes(),
                    definition.operations());
        }).toList();
    }

    @Override
    public PlatformRegistration get(UUID id) {
        return withoutSecret(find(id));
    }

    @Override
    public PlatformRegistration getByName(PlatformType platform) {
        return withoutSecret(platforms.findByPlatform(platform)
                .orElseThrow(() -> new NotFoundException(platform + " is not registered")));
    }

    @Override
    public PlatformRegistration update(UUID id, Map<String, String> appConfig) {
        PlatformRegistration r = find(id);
        requireKeys(definitions.get(r.platform()), appConfig);
        log.info("Updating app_config of {}", r.platform());
        return withoutSecret(platforms.save(new PlatformRegistration(r.id(), r.platform(), appConfig, r.enabled(),
                r.statusMessage(), r.callbackUrl(), r.createdAt(), r.updatedAt())));
    }

    @Override
    public PlatformRegistration setStatus(UUID id, boolean enabled, String message) {
        PlatformRegistration r = find(id);
        String status = enabled ? null
                : message == null || message.isBlank()
                ? r.platform() + " is currently unavailable. We are working on it." : message;
        log.info("{} is now {}", r.platform(), enabled ? "enabled" : "disabled");
        return withoutSecret(platforms.save(new PlatformRegistration(r.id(), r.platform(), r.appConfig(), enabled,
                status, r.callbackUrl(), r.createdAt(), r.updatedAt())));
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        PlatformRegistration r = find(id);
        if (accounts.existsByPlatformId(id)) {
            throw new ConflictException("Disconnect the accounts of " + r.platform() + " first");
        }
        states.deleteByPlatformId(id);
        platforms.deleteById(id);
        log.info("Deleted the registration of {}", r.platform());
    }

    private PlatformRegistration find(UUID id) {
        return platforms.findById(id).orElseThrow(() -> new NotFoundException("No registration " + id));
    }

    private void requireKeys(PlatformDefinition definition, Map<String, String> appConfig) {
        List<String> missing = definition.appConfigKeys().stream()
                .filter(key -> appConfig == null || appConfig.get(key) == null || appConfig.get(key).isBlank())
                .toList();
        if (!missing.isEmpty()) {
            throw new InvalidRequestException("Missing app_config keys: " + String.join(", ", missing));
        }
    }

    private PlatformRegistration withoutSecret(PlatformRegistration r) {
        Map<String, String> config = new LinkedHashMap<>(r.appConfig());
        config.remove(SECRET_KEY);
        return new PlatformRegistration(r.id(), r.platform(), config, r.enabled(), r.statusMessage(),
                r.callbackUrl(), r.createdAt(), r.updatedAt());
    }
}
