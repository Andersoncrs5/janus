package org.janus.modules.sso.application.service.session;

import org.janus.modules.sso.port.out.DestinationNames;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("NameDestinationUseCase")
class NameDestinationUseCaseTest {

    @Mock
    DestinationNames first;
    @Mock
    DestinationNames second;
    @Mock
    DestinationNames third;

    @Test
    @DisplayName("asks the modules until one knows what the page is for")
    void asks() {
        when(first.nameOf("/shop")).thenReturn(Optional.empty());
        when(second.nameOf("/shop")).thenReturn(Optional.of("Shop"));

        Optional<String> name = new NameDestinationUseCase(List.of(first, second, third)).execute("/shop");

        assertThat(name).contains("Shop");
        InOrder order = inOrder(first, second);
        order.verify(first).nameOf("/shop");
        order.verify(second).nameOf("/shop");
        verifyNoInteractions(third);
    }

    @Test
    @DisplayName("has no name for the pages of Janus")
    void ownPage() {
        when(first.nameOf("/account")).thenReturn(Optional.empty());

        assertThat(new NameDestinationUseCase(List.of(first)).execute("/account")).isEmpty();
    }
}
