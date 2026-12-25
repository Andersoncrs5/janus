package org.janus.modules.device.application.service;

import jakarta.enterprise.event.Event;
import org.janus.modules.device.DeviceSamples;
import org.janus.modules.device.application.dto.DeviceFilterDTO;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.event.DeviceForgotten;
import org.janus.modules.device.domain.event.DeviceRevoked;
import org.janus.modules.device.port.out.DeviceRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.device.DeviceSamples.NOW;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageDevicesUseCase")
class ManageDevicesUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID STRANGER = UUID.randomUUID();

    @Mock
    DeviceRepository repository;

    @Mock
    Event<DomainEvent> events;

    private final DeviceEntity device = DeviceSamples.device(USER);

    private ManageDevicesUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ManageDevicesUseCase(repository, events, new TestClock());
        lenient().when(repository.findOwnForUpdate(USER, device.getId())).thenReturn(Optional.of(device));
        lenient().when(repository.save(device)).thenReturn(device);
    }

    @Test
    @DisplayName("finds the devices of the user, and only them")
    void finds() {
        DeviceFilterDTO filter = new DeviceFilterDTO();
        Page<DeviceEntity> page = Page.of(List.of(device), 1, 0, 20);
        when(repository.findAll(USER, filter)).thenReturn(page);
        when(repository.findOwn(USER, device.getId())).thenReturn(Optional.of(device));

        assertThat(useCase.find(USER, filter)).isSameAs(page);
        assertThat(useCase.find(USER, device.getId()).getData()).isSameAs(device);
        assertThat(useCase.find(STRANGER, device.getId())).returns(404, Result::getStatus);
    }

    @Test
    @DisplayName("gives a device the name that the user wants, without the spaces around it")
    void renames() {
        assertThat(useCase.rename(USER, device.getId(), "  Work laptop ").getData().getName()).isEqualTo("Work laptop");

        InOrder order = inOrder(repository);
        order.verify(repository).findOwnForUpdate(USER, device.getId());
        order.verify(repository).save(device);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("throws a device out once, however often somebody asks for it")
    void revokes() {
        assertThat(useCase.revoke(USER, device.getId()).getData().getRevokedAt()).isEqualTo(NOW);
        assertThat(useCase.revoke(USER, device.getId()).getData().getRevokedAt()).isEqualTo(NOW);

        verify(events, times(1)).fire(new DeviceRevoked(USER, device.getId()));
        verify(repository, times(1)).save(device);
    }

    @Test
    @DisplayName("ends the sessions of a device before it deletes it, while they still know whose they are")
    void forgets() {
        assertThat(useCase.forget(USER, device.getId()).isSuccess()).isTrue();

        InOrder order = inOrder(events, repository);
        order.verify(events).fire(new DeviceForgotten(USER, device.getId()));
        order.verify(repository).deleteForceById(device.getId());
    }

    static Stream<Named<BiFunction<ManageDevicesUseCase, UUID, Result<?>>>> changes() {
        return Stream.of(
                Named.of("rename", (devices, id) -> devices.rename(STRANGER, id, "mine")),
                Named.of("revoke", (devices, id) -> devices.revoke(STRANGER, id)),
                Named.of("forget", (devices, id) -> devices.forget(STRANGER, id)));
    }

    @ParameterizedTest
    @MethodSource("changes")
    @DisplayName("lets nobody touch the device of another user: ")
    void ofAnother(BiFunction<ManageDevicesUseCase, UUID, Result<?>> change) {
        assertThat(change.apply(useCase, device.getId())).returns(404, Result::getStatus);

        verify(repository).findOwnForUpdate(STRANGER, device.getId());
        verifyNoMoreInteractions(repository, events);
    }

    @Test
    @DisplayName("forgets all of them with the user")
    void forgetsAll() {
        useCase.forgetAll(USER);

        verify(repository).deleteByUserId(USER);
        verifyNoInteractions(events);
    }
}
