package com.n3.mebe.user.service.impl;

import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.dto.request.UpdateAddressRequest;
import com.n3.mebe.user.entity.Address;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.repository.IAddressRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressServiceTest {

    @Mock IAddressRepository addresses;
    @InjectMocks AddressService service;

    private final Address home = address(1, "Nhà", "1 Lê Lợi");

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setListAddress(List.of(home, address(2, "Cơ quan", "2 Hai Bà Trưng")));
        home.setUser(user);
        when(addresses.findById(1)).thenReturn(Optional.of(home));
    }

    @Test
    void renamingAddress_withoutChangingIt_isAllowed() {
        assertThat(service.updateAddress(1, new UpdateAddressRequest("Nhà mẹ", "1 Lê Lợi"))).isTrue();
        assertThat(home.getTitle()).isEqualTo("Nhà mẹ");
        verify(addresses).save(home);
    }

    @Test
    void sameAsAnotherAddress_isRefused() {
        assertThatThrownBy(() -> service.updateAddress(1, new UpdateAddressRequest("Nhà", "2 Hai Bà Trưng")))
                .hasMessage(ErrorCode.Address_EXIST.getMessage());
        verify(addresses, never()).save(any());
    }

    private static Address address(int id, String title, String text) {
        Address a = new Address();
        a.setAddressId(id);
        a.setTitle(title);
        a.setAddress(text);
        return a;
    }
}
