package org.janus.modules.social.application.service.login;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.social.application.dto.login.SocialProviderDTO;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.port.in.login.IFindProvidersUseCase;
import org.janus.modules.social.port.out.SocialLoginRepository;
import org.janus.modules.social.port.out.SocialProviders;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@ApplicationScoped
@RequiredArgsConstructor
public class FindProvidersUseCase implements IFindProvidersUseCase {

    private final SocialProviders providers;
    private final SocialLoginRepository logins;
    private final PublicAddress address;

    @Override
    public List<SocialProviderDTO> all() {
        return providers.all().stream()
                .map(provider -> new SocialProviderDTO(
                        provider.id(), provider.name(), address.of("/login/with/" + provider.id())))
                .toList();
    }

    @Override
    public List<SocialProviderDTO> of(UUID userId) {
        Set<String> used = logins.findByUserId(userId).stream()
                .map(SocialLoginEntity::getProvider)
                .collect(Collectors.toSet());
        return all().stream().filter(provider -> used.contains(provider.id())).toList();
    }
}
