package com.bookstore.service;

import com.bookstore.model.User;
import com.bookstore.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 👤 UserService
 * Handles user registration, profile update, wishlist management.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /** Register a new customer */
    public User register(User user) {
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new RuntimeException("Email already registered: " + user.getEmail());
        }
        // Hash the password before saving (never store plain text!)
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRole("ROLE_USER");
        user.setActive(true);
        return userRepository.save(user);
    }

    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    public User updateProfile(User user) {
        return userRepository.save(user);
    }

    /** Change password after verifying old password */
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new RuntimeException("Current password is incorrect");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    /** Toggle a book in/out of wishlist */
    public boolean toggleWishlist(Long userId, com.bookstore.model.Book book) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        boolean alreadyWishlisted = user.getWishlist().stream()
                .anyMatch(b -> b.getId().equals(book.getId()));
        if (alreadyWishlisted) {
            user.getWishlist().removeIf(b -> b.getId().equals(book.getId()));
        } else {
            user.getWishlist().add(book);
        }
        userRepository.save(user);
        return !alreadyWishlisted; // returns true if ADDED, false if REMOVED
    }

    public long getTotalUsers() {
        return userRepository.count();
    }
}
