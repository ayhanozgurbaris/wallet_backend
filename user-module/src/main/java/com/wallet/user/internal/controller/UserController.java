package com.wallet.user.internal.controller;

import com.wallet.user.internal.dto.RegisterUserRequest;
import com.wallet.user.internal.service.UserService;

import com.wallet.common.response.ApiResponse;
import com.wallet.user.UserSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
class UserController {

    private final UserService userService;

    UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    ResponseEntity<ApiResponse<UserSummary>> register(@Valid @RequestBody RegisterUserRequest request) {
        UserSummary user = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Kullanıcı oluşturuldu", user));
    }
}
