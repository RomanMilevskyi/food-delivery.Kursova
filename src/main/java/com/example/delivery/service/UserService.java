package com.example.delivery.service;

import com.example.delivery.model.User;
import com.example.delivery.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public boolean saveUser(String username, String password) {
        if (userRepository.findByUsername(username) != null) return false;
        User user = new User();
        user.setUsername(username);
        user.setPassword(password);
        user.setLoyaltyPoints(0);
        user.setRole("USER");
        userRepository.save(user);
        return true;
    }

    public boolean authenticate(String username, String password) {
        User user = userRepository.findByUsername(username);
        return user != null && user.getPassword().equals(password);
    }

    public User findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    public boolean isAdmin(String username) {
        User user = userRepository.findByUsername(username);
        return user != null && "ADMIN".equalsIgnoreCase(user.getRole());
    }

    @Transactional
    public void addPointsForOrderTotal(String username, double orderTotal) {
        if (username == null || orderTotal < 100.0) return;
        User user = userRepository.findByUsername(username);
        if (user != null) {
            int earnedPoints = ((int) Math.floor(orderTotal / 100.0)) * 100;
            if (earnedPoints > 0) {
                user.setLoyaltyPoints(user.getLoyaltyPoints() + earnedPoints);
                userRepository.save(user);
            }
        }
    }

    @Transactional
    public boolean spendPoints(String username, int pointsCost) {
        if (username == null || pointsCost <= 0) return false;
        User user = userRepository.findByUsername(username);
        if (user == null || user.getLoyaltyPoints() < pointsCost) {
            return false;
        }
        user.setLoyaltyPoints(user.getLoyaltyPoints() - pointsCost);
        userRepository.save(user);
        return true;
    }

    @Transactional
    public boolean grantCompensationPoints(String username, int points) {
        if (username == null || points <= 0) return false;
        User user = userRepository.findByUsername(username);
        if (user == null) return false;
        user.setLoyaltyPoints(user.getLoyaltyPoints() + points);
        userRepository.save(user);
        return true;
    }

    @Transactional
    public boolean updateProfile(String username, String fullName, String phone, String email) {
        User user = userRepository.findByUsername(username);
        if (user == null) return false;
        user.setFullName(fullName != null ? fullName.trim() : "");
        user.setPhone(phone != null ? phone.trim() : "");
        user.setEmail(email != null ? email.trim() : "");
        userRepository.save(user);
        return true;
    }
}