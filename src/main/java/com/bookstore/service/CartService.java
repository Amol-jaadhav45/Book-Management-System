package com.bookstore.service;

import com.bookstore.model.*;
import com.bookstore.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 🛍️ CartService
 * Handles adding/updating/removing items in a user's cart.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CartService {

    private final CartRepository cartRepository;
    private final BookRepository bookRepository;

    /** Get or create a cart for a user */
    public Cart getOrCreateCart(User user) {
        return cartRepository.findByUser(user)
                .orElseGet(() -> {
                    Cart newCart = Cart.builder().user(user).build();
                    return cartRepository.save(newCart);
                });
    }

    /** Add a book to cart (or increase quantity if already there) */
    public Cart addToCart(User user, Long bookId, int quantity) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found"));

        if (!book.isInStock()) {
            throw new RuntimeException("Book is out of stock");
        }

        Cart cart = getOrCreateCart(user);

        // Check if book already in cart
        Optional<CartItem> existingItem = cart.getCartItems().stream()
                .filter(item -> item.getBook().getId().equals(bookId))
                .findFirst();

        if (existingItem.isPresent()) {
            // Increase quantity
            existingItem.get().setQuantity(existingItem.get().getQuantity() + quantity);
        } else {
            // Add new cart item
            CartItem newItem = CartItem.builder()
                    .cart(cart)
                    .book(book)
                    .quantity(quantity)
                    .build();
            cart.getCartItems().add(newItem);
        }

        return cartRepository.save(cart);
    }

    /** Update quantity of an item in cart */
    public Cart updateQuantity(User user, Long bookId, int newQuantity) {
        Cart cart = getOrCreateCart(user);
        if (newQuantity <= 0) {
            return removeFromCart(user, bookId);
        }
        cart.getCartItems().stream()
                .filter(item -> item.getBook().getId().equals(bookId))
                .findFirst()
                .ifPresent(item -> item.setQuantity(newQuantity));
        return cartRepository.save(cart);
    }

    /** Remove a specific book from cart */
    public Cart removeFromCart(User user, Long bookId) {
        Cart cart = getOrCreateCart(user);
        cart.getCartItems().removeIf(item -> item.getBook().getId().equals(bookId));
        return cartRepository.save(cart);
    }

    /** Empty the entire cart */
    public void clearCart(User user) {
        Cart cart = getOrCreateCart(user);
        cart.getCartItems().clear();
        cartRepository.save(cart);
    }
}
