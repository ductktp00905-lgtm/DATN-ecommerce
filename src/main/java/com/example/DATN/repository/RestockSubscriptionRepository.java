package com.example.DATN.repository;

import com.example.DATN.entity.RestockSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RestockSubscriptionRepository extends JpaRepository<RestockSubscription, Integer> {
    List<RestockSubscription> findByProduct_ProductIDAndNotifiedFalse(Integer productId);
    List<RestockSubscription> findByProduct_ProductIDAndVariantIdAndNotifiedFalse(Integer productId, Integer variantId);
    List<RestockSubscription> findByUser_UserIDAndNotifiedTrueOrderByNotifiedAtDesc(Integer userId);
    boolean existsByProduct_ProductIDAndVariantIdAndContactPhoneAndNotifiedFalse(Integer productId, Integer variantId, String contactPhone);
}
