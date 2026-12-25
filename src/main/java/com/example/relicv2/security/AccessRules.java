package com.example.relicv2.security;

import com.example.relicv2.repository.OrderRepository;
import com.example.relicv2.util.UserAuthenticationHelper;
import org.springframework.stereotype.Component;

/** Ownership checks used by {@code @PreAuthorize} on the controllers. */
@Component("access")
public class AccessRules {
    private final UserAuthenticationHelper userAuthenticationHelper;
    private final OrderRepository orderRepository;

    public AccessRules(UserAuthenticationHelper userAuthenticationHelper, OrderRepository orderRepository) {
        this.userAuthenticationHelper = userAuthenticationHelper;
        this.orderRepository = orderRepository;
    }

    public boolean isSelf(Long userId) {
        return userAuthenticationHelper.getLoggedInUser().getId().equals(userId);
    }

    /** Vendors need the address of anyone who has ordered from them. */
    public boolean isVendorOf(Long customerId) {
        Long vendorId = userAuthenticationHelper.getLoggedInUser().getId();
        return orderRepository.existsByVendorIdAndCustomerId(vendorId, customerId);
    }
}
