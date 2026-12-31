package com.n3.mebe.auth.security;

import com.n3.mebe.user.api.UserApi;
import com.n3.mebe.user.api.LoginAccount;
import com.n3.mebe.shared.security.AuthorityResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailService implements UserDetailsService {

    private final UserApi userApi;
    private final AuthorityResolver authorityResolver;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        LoginAccount account = userApi.findLoginAccount(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        var access = authorityResolver.resolve(account.user().userId());
        return User.withUsername(username)
                .password(account.passwordHash())
                .disabled(!access.active())
                .authorities(access.authorities().stream().map(SimpleGrantedAuthority::new).toList())
                .build();
    }
}
