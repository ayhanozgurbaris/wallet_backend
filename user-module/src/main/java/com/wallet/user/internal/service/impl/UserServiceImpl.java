package com.wallet.user.internal.service.impl;

import com.wallet.user.internal.dto.RegisterUserRequest;
import com.wallet.user.internal.entity.User;
import com.wallet.user.internal.exception.EmailAlreadyRegisteredException;
import com.wallet.user.internal.mapper.UserMapper;
import com.wallet.user.internal.repository.UserRepository;
import com.wallet.user.internal.service.UserService;

import com.wallet.user.UserRegistered;
import com.wallet.user.UserSummary;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
class UserServiceImpl implements UserService {

    /** Kimlik doğrulama eklenene kadar "giriş yapmış" sayılan kullanıcı (V2 migration'ında eklendi). */
    private static final long DEMO_USER_ID = 1L;

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final ApplicationEventPublisher events;

    UserServiceImpl(UserRepository userRepository, UserMapper userMapper, ApplicationEventPublisher events) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.events = events;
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

    /**
     * Bu metot cüzdan açmaz, wallet modülünü tanımaz bile. Sadece "kullanıcı kaydoldu" der;
     * bununla ne yapılacağına dinleyen modüller karar verir.
     */
    @Override
    @Transactional
    public UserSummary register(RegisterUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }

        User user = userRepository.save(new User(request.fullName().trim(), email));

        // Olay hemen yayınlanır ama dinleyici (@ApplicationModuleListener) ancak bu transaction
        // başarıyla COMMIT olduktan sonra çalışır. Kayıt geri alınırsa cüzdan da açılmaz.
        events.publishEvent(new UserRegistered(user.getId(), user.getFullName()));

        return userMapper.toSummary(user);
    }
}
