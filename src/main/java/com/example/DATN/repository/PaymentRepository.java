/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */

package com.example.DATN.repository;

import com.example.DATN.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Integer> {
    Payment findByOrder_OrderID(Integer orderId);

    List<Payment> findByMethodAndStatus(String method, String status);

    List<Payment> findByMethodAndStatusAndOrder_User_UserID(String method, String status, Integer userId);

    List<Payment> findByMethodAndStatusAndOrder_OrderedByUser_UserID(String method, String status, Integer userId);
}
