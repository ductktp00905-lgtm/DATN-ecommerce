/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */

package com.example.DATN.service;

import com.example.DATN.entity.User;

/**
 * Interface định nghĩa các nghiệp vụ xử lý tài khoản người dùng, phân quyền và xác thực.
 * @author Tuấn Anh
 */
public interface UserService {
    User register(String username, String rawPassword, String email, String fullName, String phone);
    User register(String username, String rawPassword, String email, String fullName, String phone, String shippingAddress);
    boolean isUsernameTaken(String username);
    boolean isEmailTaken(String email);
}

