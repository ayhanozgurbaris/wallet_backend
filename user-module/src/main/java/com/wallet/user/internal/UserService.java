package com.wallet.user.internal;

import com.wallet.user.UserApi;
import com.wallet.user.UserSummary;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
class UserService implements UserApi {

    // DB ve kimlik doğrulama eklenene kadar mock veri
    private static final UserSummary MOCK_USER = new UserSummary(1L, "Ahmet Yılmaz");

    @Override
    public Optional<UserSummary> findById(Long userId) {
        return MOCK_USER.id().equals(userId) ? Optional.of(MOCK_USER) : Optional.empty();
    }

    @Override
    public UserSummary currentUser() {
        return MOCK_USER;
    }
}
