package com.example.DATN.repository;

import com.example.DATN.entity.InstallationBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InstallationBookingRepository extends JpaRepository<InstallationBooking, Integer> {
    List<InstallationBooking> findAllByOrderByCreatedAtDesc();
    List<InstallationBooking> findByUser_UserIDOrderByCreatedAtDesc(Integer userId);
    List<InstallationBooking> findByCustomerPhoneContainingOrderByCreatedAtDesc(String phone);
    long countByStatus(String status);
}
