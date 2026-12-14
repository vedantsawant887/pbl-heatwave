package com.heatwave.service;

import com.heatwave.dto.ProfileUpdateRequest;
import com.heatwave.dto.UserResponse;
import com.heatwave.exception.ConflictException;
import com.heatwave.exception.ResourceNotFoundException;
import com.heatwave.model.User;
import com.heatwave.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public UserResponse getProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return UserResponse.fromUser(user);
    }

    public User getUserEntity(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    @Transactional
    public UserResponse updateProfile(Long userId, ProfileUpdateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailAndNotUserId(normalizedEmail, userId)) {
            throw new ConflictException("The email address '" + normalizedEmail + "' is already in use by another account.");
        }

        user.setFullName(request.getFullName().trim());
        user.setEmail(normalizedEmail);
        user.setCity(request.getCity().trim());
        user.setLatitude(request.getLatitude());
        user.setLongitude(request.getLongitude());

        userRepository.update(user);
        return UserResponse.fromUser(user);
    }
}
