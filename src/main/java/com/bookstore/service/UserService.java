package com.bookstore.service;

import com.bookstore.dao.UserJdbcDao;
import com.bookstore.model.Book;
import com.bookstore.model.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * UserService backed by pure JDBC (UserJdbcDao).
 */
@Service
public class UserService {

    private final UserJdbcDao userJdbcDao;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserJdbcDao userJdbcDao, PasswordEncoder passwordEncoder) {
        this.userJdbcDao = userJdbcDao;
        this.passwordEncoder = passwordEncoder;
    }

    public User register(User user) {
        if (userJdbcDao.existsByEmail(user.getEmail())) {
            throw new RuntimeException("Email already registered: " + user.getEmail());
        }
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRole("ROLE_USER");
        user.setMfaEnabled(user.getMfaEnabled() == null || Boolean.TRUE.equals(user.getMfaEnabled()));
        user.setActive(true);
        user.setEmailVerified(true);
        return userJdbcDao.insert(user);
    }

    public Optional<User> findByEmail(String email) {
        return userJdbcDao.findByEmail(email);
    }

    public Optional<User> findById(Long id) {
        return userJdbcDao.findById(id);
    }

    public User updateProfile(User user) {
        return userJdbcDao.updateProfile(user);
    }

    public void changePassword(Long userId, String oldPassword, String newPassword) {
        User user = userJdbcDao.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new RuntimeException("Current password is incorrect");
        }
        userJdbcDao.updatePassword(userId, passwordEncoder.encode(newPassword));
    }

    public boolean toggleWishlist(Long userId, Book book) {
        return userJdbcDao.toggleWishlist(userId, book.getId());
    }

    public List<Book> getWishlist(Long userId) {
        return userJdbcDao.getWishlist(userId);
    }

    public void setMfaEnabled(Long userId, boolean enabled) {
        userJdbcDao.updateMfaEnabled(userId, enabled);
    }

    public long getTotalUsers() {
        return userJdbcDao.count();
    }
}
