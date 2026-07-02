package com.nimbleways.springboilerplate.services.implementations;

import java.time.LocalDate;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.nimbleways.springboilerplate.entities.Order;
import com.nimbleways.springboilerplate.entities.Product;
import com.nimbleways.springboilerplate.repositories.ProductRepository;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProductService {

    private final ProductRepository productRepository;

    private final NotificationService notificationService;

    public ProductService(ProductRepository productRepository, NotificationService notificationService) {
        this.productRepository = productRepository;
        this.notificationService = notificationService;
    }

    public void notifyDelay(int leadTime, Product product) {
        product.setLeadTime(leadTime);
        productRepository.save(product);
        notificationService.sendDelayNotification(leadTime, product.getName());
    }

    public void handleSeasonalProduct(Product product) {
        if (LocalDate.now().plusDays(product.getLeadTime()).isAfter(product.getSeasonEndDate())) {
            notificationService.sendOutOfStockNotification(product.getName());
            product.setAvailable(0);
            productRepository.save(product);
        } else if (product.getSeasonStartDate().isAfter(LocalDate.now())) {
            notificationService.sendOutOfStockNotification(product.getName());
            productRepository.save(product);
        } else {
            notifyDelay(product.getLeadTime(), product);
        }
    }

    public void handleExpiredProduct(Product product) {
        if (product.getAvailable() > 0 && product.getExpiryDate().isAfter(LocalDate.now())) {
            product.setAvailable(product.getAvailable() - 1);
            productRepository.save(product);
        } else {
            notificationService.sendExpirationNotification(product.getName(), product.getExpiryDate());
            product.setAvailable(0);
            productRepository.save(product);
        }
    }

    public void decreaseStock(Product product) {
        product.setAvailable(product.getAvailable() - 1);
        productRepository.save(product);
    }
    public void processOrder(Order order) {
        Set<Product> products = order.getItems();
        for (Product product : products) {
            LocalDate now = LocalDate.now();
            switch (product.getType()) {
                case "NORMAL":
                    if (product.getAvailable() > 0) {
                        decreaseStock(product);
                    } else {
                        int leadTime = product.getLeadTime();
                        if (leadTime > 0) {
                            notifyDelay(leadTime, product);
                        }
                    }
                    break;

                case "SEASONAL":
                    if ((now.isAfter(product.getSeasonStartDate())
                            && now.isBefore(product.getSeasonEndDate())
                            && product.getAvailable() > 0)) {
                        decreaseStock(product);
                    } else {
                        handleSeasonalProduct(product);
                    }
                    break;

                case "EXPIRABLE":
                    if (product.getAvailable() > 0
                            && product.getExpiryDate().isAfter(now)) {
                        decreaseStock(product);
                    } else {
                        handleExpiredProduct(product);
                    }
                    break;

                default:
                    throw new IllegalStateException("Unknown product type: " + product.getType());
            }

        }
    }
}