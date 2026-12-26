package org.janus.modules.device.application.service;

import org.janus.modules.device.DeviceSamples;
import org.janus.modules.device.application.dto.UserDeviceFilterDTO;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.port.in.IManageDevicesUseCase;
import org.janus.modules.device.port.out.DeviceRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AdministerDevicesUseCase")
class AdministerDevicesUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID DEVICE = UUID.randomUUID();
    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();

    @Mock
    DeviceRepository repository;

    @Mock
    OperatorLimits limits;

    @Mock
    IManageDevicesUseCase devices;

    @InjectMocks
    AdministerDevicesUseCase useCase;

    @Test
    @DisplayName("finds the devices of everybody")
    void finds() {
        UserDeviceFilterDTO filter = new UserDeviceFilterDTO();
        Page<DeviceEntity> page = Page.empty(0, 20);
        when(repository.findAll(filter)).thenReturn(page);

        assertThat(useCase.find(filter)).isSameAs(page);
    }

    @Test
    @DisplayName("throws the device of a user out, after a look at what the operator may do")
    void revokes() {
        Result<DeviceEntity> revoked = Result.ok(DeviceSamples.device(USER));
        when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.ok());
        when(devices.revoke(USER, DEVICE)).thenReturn(revoked);

        assertThat(useCase.revoke(USER, DEVICE, OPERATOR)).isSameAs(revoked);

        InOrder order = inOrder(limits, devices);
        order.verify(limits).checkUser(USER, OPERATOR);
        order.verify(devices).revoke(USER, DEVICE);
    }

    @Test
    @DisplayName("leaves the devices alone of who can do more than the operator")
    void stronger() {
        when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.forbidden("The user can do more than you"));

        assertThat(useCase.revoke(USER, DEVICE, OPERATOR)).returns(403, Result::getStatus);
        verifyNoInteractions(devices);
    }
}
