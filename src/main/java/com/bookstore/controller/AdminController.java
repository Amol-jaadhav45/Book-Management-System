package com.bookstore.controller;

import com.bookstore.jdbc.DbmsInspectorJdbcDao;
import com.bookstore.model.Book;
import com.bookstore.model.Order;
import com.bookstore.service.BookService;
import com.bookstore.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AdminController
 * Dedicated /api/admin/** REST API protected by ROLE_ADMIN.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final BookService bookService;
    private final OrderService orderService;
    private final DbmsInspectorJdbcDao dbmsInspectorJdbcDao;

    public AdminController(BookService bookService,
                           OrderService orderService,
                           DbmsInspectorJdbcDao dbmsInspectorJdbcDao) {
        this.bookService = bookService;
        this.orderService = orderService;
        this.dbmsInspectorJdbcDao = dbmsInspectorJdbcDao;
    }

    @PostMapping("/books")
    public ResponseEntity<Book> createBook(@RequestBody Book book) {
        return ResponseEntity.ok(bookService.addBook(book));
    }

    @PutMapping("/books/{id}")
    public ResponseEntity<?> updateBook(@PathVariable Long id, @RequestBody Book updatedBook) {
        return bookService.findById(id).map(existing -> {
            updatedBook.setId(id);
            if (updatedBook.getRating() == null) updatedBook.setRating(existing.getRating());
            if (updatedBook.getReviewCount() == null) updatedBook.setReviewCount(existing.getReviewCount());
            if (updatedBook.getSoldCount() == null) updatedBook.setSoldCount(existing.getSoldCount());
            return ResponseEntity.ok(bookService.updateBook(updatedBook));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/books/{id}")
    public ResponseEntity<Map<String, String>> deleteBook(@PathVariable Long id) {
        bookService.deleteBook(id);
        return ResponseEntity.ok(Map.of("message", "Book soft-deleted via JDBC"));
    }

    @PostMapping("/books/{id}/restock")
    public ResponseEntity<Map<String, Object>> restockBook(@PathVariable Long id,
                                                           @RequestBody Map<String, Integer> payload) {
        int qty = payload.getOrDefault("quantity", 0);
        return ResponseEntity.ok(dbmsInspectorJdbcDao.callRestockProcedure(id, qty));
    }

    @GetMapping("/orders")
    public ResponseEntity<Map<String, Object>> listAllOrders() {
        return ResponseEntity.ok(dbmsInspectorJdbcDao.queryNamedView("vw_order_details"));
    }

    @PutMapping("/orders/{id}/status")
    public ResponseEntity<?> updateOrderStatus(@PathVariable Long id,
                                               @RequestBody Map<String, String> payload) {
        Order.OrderStatus status = Order.OrderStatus.valueOf(payload.get("status"));
        Order updated = orderService.updateStatus(id, status);
        return ResponseEntity.ok(Map.of("message", "Order status updated", "status", updated.getStatus()));
    }
}
