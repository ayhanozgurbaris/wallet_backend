package com.wallet.user.internal.service;

import com.wallet.user.internal.dto.RegisterUserRequest;

import com.wallet.user.UserApi;
import com.wallet.user.UserSummary;

/**
 * User modülünün servis sözleşmesi: modül içindeki her şeyin (controller vb.) kullandığı metotlar.
 * <p>
 * İki katman var:
 * <ul>
 *   <li>{@link UserApi} (public, kök pakette): DİĞER modüllerin çağırabileceği metotlar
 *       ({@code findById}, {@code currentUser}). Bu interface onları miras alır.</li>
 *   <li>{@code UserService} (internal): modülün kendi içinde kullandığı ek metotlar.
 *       Diğer modüller bu interface'i göremez; örneğin wallet modülü kullanıcı kaydedemez.</li>
 * </ul>
 * Implementasyon: {@link UserServiceImpl}.
 */
public interface UserService extends UserApi {

    /**
     * Yeni kullanıcı kaydeder ve {@link com.wallet.user.UserRegistered} olayını yayınlar.
     * E-posta küçük harfe çevrilerek saklanır.
     *
     * @throws EmailAlreadyRegisteredException aynı e-postayla kayıtlı kullanıcı varsa (409)
     */
    UserSummary register(RegisterUserRequest request);
}
