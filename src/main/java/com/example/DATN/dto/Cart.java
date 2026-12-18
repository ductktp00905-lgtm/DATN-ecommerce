package com.example.DATN.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public class Cart implements Serializable {

    private Map<String, CartItem> items = new LinkedHashMap<>();

    public void addItem(CartItem newItem) {
        String key = newItem.getItemKey();
        if (items.containsKey(key)) {
            CartItem existing = items.get(key);
            existing.setQuantity(existing.getQuantity() + newItem.getQuantity());
        } else {
            items.put(key, newItem);
        }
    }

    public void updateQuantity(String key, Integer quantity) {
        if (items.containsKey(key)) {
            if (quantity <= 0) {
                items.remove(key);
            } else {
                items.get(key).setQuantity(quantity);
            }
        }
    }

    // Tương thích ngược với Integer productId
    public void updateQuantity(Integer productId, Integer quantity) {
        updateQuantity(String.valueOf(productId), quantity);
    }

    public void removeItem(String key) {
        items.remove(key);
    }

    // Tương thích ngược với Integer productId
    public void removeItem(Integer productId) {
        // Remove either matching exact key or matching productId
        items.remove(String.valueOf(productId));
        items.entrySet().removeIf(e -> e.getValue().getProductId().equals(productId));
    }

    public void clear() {
        items.clear();
    }

    /** Tạo giỏ con chỉ gồm các mục khách đã tích chọn để thanh toán. */
    public Cart createSubCart(Collection<String> selectedKeys) {
        Cart sub = new Cart();
        if (selectedKeys == null || selectedKeys.isEmpty()) {
            for (Map.Entry<String, CartItem> e : items.entrySet()) {
                sub.items.put(e.getKey(), e.getValue());
            }
            return sub;
        }
        Set<String> allowed = new LinkedHashSet<>(selectedKeys);
        for (Map.Entry<String, CartItem> e : items.entrySet()) {
            if (allowed.contains(e.getKey())) {
                sub.items.put(e.getKey(), e.getValue());
            }
        }
        return sub;
    }

    /** Chỉ xóa đúng các sản phẩm đã đặt mua, giữ nguyên các sản phẩm khách chưa chọn trong giỏ. */
    public void removeItemsByKeys(Collection<String> keys) {
        if (keys == null || keys.isEmpty()) {
            items.clear();
            return;
        }
        for (String key : keys) {
            items.remove(key);
        }
    }

    public BigDecimal getTotalAmount() {
        return items.values().stream()
                .map(CartItem::getSubTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public int getTotalItems() {
        return items.values().stream().mapToInt(CartItem::getQuantity).sum();
    }

    public Map<String, CartItem> getItems() {
        return items;
    }
}
