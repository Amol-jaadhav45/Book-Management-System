package com.bookstore.config;

import com.bookstore.dao.UserJdbcDao;
import com.bookstore.model.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * CustomUserDetailsService
 * Loads user credentials and role from MySQL via pure JDBC (UserJdbcDao).
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserJdbcDao userJdbcDao;

    public CustomUserDetailsService(UserJdbcDao userJdbcDao) {
        this.userJdbcDao = userJdbcDao;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userJdbcDao.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("No user found with email: " + email));

        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())
                .password(user.getPassword())
                .roles(user.getRole().replace("ROLE_", ""))
                .disabled(!Boolean.TRUE.equals(user.getActive()))
                .build();
    }
}
