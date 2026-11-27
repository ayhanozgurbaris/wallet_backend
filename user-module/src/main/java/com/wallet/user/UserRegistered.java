package com.wallet.user;

/**
 * Domain event: "Yeni bir kullanıcı kaydoldu."
 * <p>
 * Geçmiş zamanla adlandırılır, çünkü olmuş bir şeyi bildirir; kimseye emir vermez.
 * User modülü bu olayı kimin dinlediğini bilmez (şu an wallet modülü dinleyip cüzdan açıyor).
 * <p>
 * Public API'nin parçasıdır (kök pakette), çünkü diğer modüller bu tipi dinler.
 * Sadece basit, değişmez veri taşır; entity taşımaz. Mikroserviste bu kayıt
 * JSON'a çevrilip Kafka/RabbitMQ üzerinden gönderilecek.
 */
public record UserRegistered(Long userId, String fullName) {
}
