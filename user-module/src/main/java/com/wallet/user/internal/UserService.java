package com.wallet.user.internal;

import com.wallet.user.UserApi;
import com.wallet.user.UserSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Transactional(readOnly = true)
class UserService implements UserApi {

    /** Kimlik doğrulama eklenene kadar "giriş yapmış" sayılan kullanıcı (V2 migration'ında eklendi). */
    private static final long DEMO_USER_ID = 1L;

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    UserService(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    @Override
    public Optional<UserSummary> findById(Long userId) {
        return userRepository.findById(userId).map(userMapper::toSummary);
    }

    @Override
    public UserSummary currentUser() {
        return findById(DEMO_USER_ID)
                .orElseThrow(() -> new IllegalStateException("Demo kullanıcı (id=1) veritabanında yok"));
    }
}
