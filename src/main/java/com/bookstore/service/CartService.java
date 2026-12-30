package com.bookstore.service;

import com.bookstore.dao.CartJdbcDao;
import com.bookstore.model.Cart;
import com.bookstore.model.User;
import org.springframework.stereotype.Service;

/**
 * CartService backed by pure JDBC (CartJdbcDao).
 */
@Service
public class CartService {

    private final CartJdbcDao cartJdbcDao;

    public CartService(CartJdbcDao cartJdbcDao) {
        this.cartJdbcDao = cartJdbcDao;
    }

    public Cart getOrCreateCart(User user) {
        return cartJdbcDao.getOrCreateCart(user.getId());
    }

    public Cart addToCart(User user, Long bookId, int quantity) {
        return cartJdbcDao.addToCart(user.getId(), bookId, quantity);
    }

    public Cart updateQuantity(User user, Long bookId, int newQuantity) {
        return cartJdbcDao.updateQuantity(user.getId(), bookId, newQuantity);
    }

    public Cart removeFromCart(User user, Long bookId) {
        return cartJdbcDao.removeFromCart(user.getId(), bookId);
    }

    public void clearCart(User user) {
        cartJdbcDao.clearCart(user.getId());
    }
}
