package com.restaurant.saas_backend.security;

import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.NonNull;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * Authenticate a user from the database.
 */
@Component("userDetailsService")
public class UserModelDetailsService implements UserDetailsService {

    private static final Logger log = LoggerFactory.getLogger(UserModelDetailsService.class);

    private final UserRepository userRepository;

    public UserModelDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(final @NonNull String login) throws UsernameNotFoundException {
        log.debug("Authenticating user '{}'", login);
        String lowercaseLogin = login.toLowerCase();

        User user = userRepository.findByEmail(lowercaseLogin)
                .orElseThrow(() -> new UsernameNotFoundException("User with email " + lowercaseLogin + " was not found in the database"));

        return createSpringSecurityUser(user);
    }

    private org.springframework.security.core.userdetails.User createSpringSecurityUser(User user) {
        if (!user.isActivated()) {
            throw new UserNotActivatedException("User " + user.getEmail() + " was not activated");
        }

        List<GrantedAuthority> grantedAuthorities = Collections.singletonList(
                new SimpleGrantedAuthority("ROLE_USER")
        );

        return new org.springframework.security.core.userdetails.User(
                user.getEmail(),
                user.getPasswordHash(),
                grantedAuthorities
        );
    }
}