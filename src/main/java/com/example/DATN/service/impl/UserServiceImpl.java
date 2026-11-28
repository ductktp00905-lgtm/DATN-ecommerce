/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package com.example.DATN.service.impl;

import com.example.DATN.entity.User;
import com.example.DATN.entity.UserAddress;
import com.example.DATN.repository.UserAddressRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserAddressRepository userAddressRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public User register(String username, String rawPassword, String email, String fullName, String phone) {
        return register(username, rawPassword, email, fullName, phone, null);
    }

    @Override
    @Transactional
    public User register(String username, String rawPassword, String email, String fullName, String phone, String shippingAddress) {
        if (isUsernameTaken(username)) {
            throw new IllegalStateException("Tên đăng nhập đã tồn tại");
        }
        if (isEmailTaken(email)) {
            throw new IllegalStateException("Email đã được sử dụng");
        }
        if (shippingAddress == null || shippingAddress.trim().isEmpty()) {
            throw new IllegalStateException("Vui lòng nhập ít nhất 1 địa chỉ giao hàng");
        }
        if (phone == null || phone.trim().isEmpty()) {
            throw new IllegalStateException("Vui lòng nhập số điện thoại");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPhone(phone.trim());
        user.setRole("CUSTOMER");
        user.setIsActive(true);

        User saved = userRepository.save(user);

        UserAddress defaultAddr = new UserAddress();
        defaultAddr.setUser(saved);
        defaultAddr.setRecipientName(fullName != null && !fullName.trim().isEmpty() ? fullName.trim() : username);
        defaultAddr.setPhone(phone.trim());
        defaultAddr.setDetailAddress(shippingAddress.trim());
        defaultAddr.setAddressLabel("Nhà riêng");
        defaultAddr.setIsDefault(true);
        defaultAddr.setCreatedAt(LocalDateTime.now());
        userAddressRepository.save(defaultAddr);

        return saved;
    }

    @Override
    public boolean isUsernameTaken(String username) {
        return userRepository.existsByUsername(username);
    }

    @Override
    public boolean isEmailTaken(String email) {
        return userRepository.existsByEmail(email);
    }
}
