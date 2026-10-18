package com.bookstore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 📚 BookStore - Book Management System
 * Main entry point of the application.
 * @SpringBootApplication starts the entire Spring Boot app.
 */
@SpringBootApplication
public class BookStoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(BookStoreApplication.class, args);
        System.out.println("========================================");
        System.out.println(" 📚 BookStore Application Started!");
        System.out.println(" 🌐 Visit: http://localhost:8080");
        System.out.println("========================================");
    }
}
