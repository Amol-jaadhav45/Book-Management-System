package com.bookstore.service;

import com.bookstore.model.Book;
import com.bookstore.model.Cart;
import com.bookstore.model.CartItem;
import com.bookstore.model.User;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.CartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * CartService
 * Handles adding, updating, and removing items in a user's persistent cart.
 */
@Service
@Transactional
public class CartService {

    private final CartRepository cartRepository;
    private final BookRepository bookRepository;

    public CartService(CartRepository cartRepository, BookRepository bookRepository) {
        this.cartRepository = cartRepository;
        this.bookRepository = bookRepository;
    }

    public Cart getOrCreateCart(User user) {
        return cartRepository.findByUser(user)
                .orElseGet(() -> {
                    Cart newCart = Cart.builder().user(user).build();
                    return cartRepository.save(newCart);
                });
    }

    public Cart addToCart(User user, Long bookId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found"));

        if (!Boolean.TRUE.equals(book.isInStock())) {
            throw new RuntimeException("Book is out of stock");
        }

        Cart cart = getOrCreateCart(user);

        Optional<CartItem> existingItem = cart.getCartItems().stream()
                .filter(item -> item.getBook().getId().equals(bookId))
                .findFirst();

        if (existingItem.isPresent()) {
            int updatedQty = existingItem.get().getQuantity() + quantity;
            if (updatedQty > book.getStockQuantity()) {
                throw new RuntimeException("Only " + book.getStockQuantity() + " copies available in stock");
            }
            existingItem.get().setQuantity(updatedQty);
        } else {
            if (quantity > book.getStockQuantity()) {
                throw new RuntimeException("Only " + book.getStockQuantity() + " copies available in stock");
            }
            CartItem newItem = CartItem.builder()
                    .cart(cart)
                    .book(book)
                    .quantity(quantity)
                    .build();
            cart.getCartItems().add(newItem);
        }

        return cartRepository.save(cart);
    }

    public Cart updateQuantity(User user, Long bookId, int newQuantity) {
        Cart cart = getOrCreateCart(user);
        if (newQuantity <= 0) {
            return removeFromCart(user, bookId);
        }
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found"));
        if (newQuantity > book.getStockQuantity()) {
            throw new RuntimeException("Only " + book.getStockQuantity() + " copies available in stock");
        }
        cart.getCartItems().stream()
                .filter(item -> item.getBook().getId().equals(bookId))
                .findFirst()
                .ifPresent(item -> item.setQuantity(newQuantity));
        return cartRepository.save(cart);
    }

    public Cart removeFromCart(User user, Long bookId) {
        Cart cart = getOrCreateCart(user);
        cart.getCartItems().removeIf(item -> item.getBook().getId().equals(bookId));
        return cartRepository.save(cart);
    }

    public void clearCart(User user) {
        Cart cart = getOrCreateCart(user);
        cart.getCartItems().clear();
        cartRepository.save(cart);
    }
}
