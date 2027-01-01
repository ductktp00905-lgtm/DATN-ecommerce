/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package com.example.DATN.service.impl;

import com.example.DATN.entity.User;
import com.example.DATN.entity.UserAddress;
import com.example.DATN.repository.UserAddressRepository;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.AccountVerificationService;
import com.example.DATN.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserAddressRepository userAddressRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired(required = false)
    private AccountVerificationService accountVerificationService;

    @Override
    @Transactional
    public User register(String username, String rawPassword, String email, String fullName, String phone) {
        return register(username, rawPassword, email, fullName, phone, null);
    }

    @Override
    @Transactional
    public User register(String username, String rawPassword, String email, String fullName, String phone, String shippingAddress) {
        String cleanUser = username != null ? username.trim() : "";
        String cleanEmail = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
        String cleanPhone = phone != null ? phone.trim() : "";

        if (isUsernameTaken(cleanUser)) {
            throw new IllegalStateException("Tên đăng nhập đã tồn tại");
        }
        if (accountVerificationService != null) {
            AccountVerificationService.ValidationResult emailCheck = accountVerificationService.validateRealEmail(cleanEmail);
            if (!emailCheck.valid()) {
                throw new IllegalStateException(emailCheck.message());
            }
            cleanEmail = emailCheck.normalized();

            AccountVerificationService.ValidationResult phoneCheck = accountVerificationService.validateRealPhone(cleanPhone);
            if (!phoneCheck.valid()) {
                throw new IllegalStateException(phoneCheck.message());
            }
            cleanPhone = phoneCheck.normalized();
        }
        if (isEmailTaken(cleanEmail)) {
            throw new IllegalStateException("Email đã được sử dụng");
        }
        if (userRepository.findByPhone(cleanPhone).isPresent()) {
            throw new IllegalStateException("Số điện thoại này đã được đăng ký cho tài khoản khác");
        }
        if (shippingAddress == null || shippingAddress.trim().isEmpty()) {
            throw new IllegalStateException("Vui lòng nhập ít nhất 1 địa chỉ giao hàng");
        }
        if (cleanPhone.isEmpty()) {
            throw new IllegalStateException("Vui lòng nhập số điện thoại");
        }

        User user = new User();
        user.setUsername(cleanUser);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setEmail(cleanEmail);
        user.setFullName(fullName);
        user.setPhone(cleanPhone);
        user.setRole("CUSTOMER");
        user.setIsActive(true);
        user.setEmailVerified(false);
        user.setPhoneVerified(false);
        user.setRequireFirstLoginOtp(false);

        User saved = userRepository.save(user);

        UserAddress defaultAddr = new UserAddress();
        defaultAddr.setUser(saved);
        defaultAddr.setRecipientName(fullName != null && !fullName.trim().isEmpty() ? fullName.trim() : cleanUser);
        defaultAddr.setPhone(cleanPhone);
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
