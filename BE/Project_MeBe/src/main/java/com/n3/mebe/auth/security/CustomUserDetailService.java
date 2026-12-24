package com.n3.mebe.auth.security;

import com.n3.mebe.shared.security.AuthorityResolver;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.repository.IUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailService implements UserDetailsService {

    private final IUserRepository userRepository;
    private final AuthorityResolver authorityResolver;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new UsernameNotFoundException("User not found");
        }
        var access = authorityResolver.resolve(user.getUserId());
        return org.springframework.security.core.userdetails.User.withUsername(username)
                .password(user.getPassword())
                .disabled(!access.active())
                .authorities(access.authorities().stream().map(SimpleGrantedAuthority::new).toList())
                .build();
    }
}
